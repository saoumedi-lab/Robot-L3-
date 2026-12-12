import java.util.Arrays;
import lejos.hardware.Button;
import lejos.hardware.ev3.LocalEV3;
import lejos.hardware.port.Port;
import lejos.hardware.sensor.EV3TouchSensor;
import lejos.robotics.SampleProvider;
import lejos.hardware.sensor.EV3ColorSensor;        
import lejos.robotics.Color;                                   
import lejos.robotics.filter.MeanFilter;
import lejos.utility.Delay;
import lejos.hardware.port.SensorPort;
import lejos.hardware.sensor.EV3UltrasonicSensor;

/**
* Gère l'initialisation, lalecture et la fermeture des capteurs du robotEV3:
* capteur de pression (port S3), capteur de couleur RGB (port S2) et 
* capteur à ultrason (port S4).
*/
public class Capteur {

	// ==========================================
    // === PARTIE CAPTEUR DE PRESSION         ===
    // ==========================================
	
    // Représente la prise physique sur la brique EV3
    Port portPression;

    // Objet représentant notre capteur de contact physique
    EV3TouchSensor capteurPression;

    // Le mode de lecture du capteur (le cptr prend pas de mesures) 
    SampleProvider modePression; 

    // Tableau recevent les valeurs décimales retournées par le capteur
    float[] echantillonPression;

	// ==========================================
    // ===     PARTIE CAPTEUR DE COULEUR      ===
    // ==========================================

	private Port portCouleur;

	// Le capteur de couleur physique
	private EV3ColorSensor capteurCouleur;

	// Fait la moyenne de plusieurs mesure à chaque lecture
	private SampleProvider moyenne;

	// Tableau qui reçoit la mesure RGB: rouge = [0], vert = [1], bleu = [2]
	private float[] mesure;

	// Noms des couleurs reconnues 
	private final String[] noms = {"fond", "blanc", "vert", "bleu", "rouge", "noir", "jaune"};

	// Valeurs R, G, B d chaque surface
	private final float[][] references = {
		{0.07f, 0.087f, 0.082f}, // fond
		{0.19f, 0.19f, 0.18f}, // blanc
		{0.04f, 0.089f, 0.032f}, // vert
		{0.013f, 0.032f, 0.051f}, // bleu
		{0.99f, 0.038f, 0.026f}, // rouge
		{0.014f, 0.029f, 0.013f}, // noir
		{0.166f, 0.154f, 0.043f}  // jaune
	};

	// Distance max acceptée entre ce que voit le capteur et une reference
	private final static float ERREUR = 0.05f;

   /**
	* Initialise le capteur de pression sur le port S3 (mode {@code "Touch"})
	* et le capteur de couleur sur le port S2 (mode RGB avec filtre moyenneur).
	*/
    public Capteur() {

	// ==========================================
    // ===    PARTIE CAPTEUR DE PRESSION      ===
    // ==========================================
		
        portPression = LocalEV3.get().getPort("S3"); 
        capteurPression = new EV3TouchSensor(portPression);
        modePression = capteurPression.getMode("Touch");
        echantillonPression = new float[modePression.sampleSize()];

	// ==========================================
    // ===     PARTIE CAPTEUR DE COULEUR      ===
    // ==========================================

		portCouleur = LocalEV3.get().getPort("S2");
		capteurCouleur = new EV3ColorSensor(portCouleur);
		capteurCouleur.setFloodlight(Color.WHITE);
		moyenne = new MeanFilter(capteurCouleur.getRGBMode(), 2);
		mesure = new float[moyenne.sampleSize()];
    }

	// ==========================================
    // ===    PARTIE CAPTEUR DE PRESSION      ===
    // ==========================================

	/**
	* Indique si le capteur de pression est actuellemnt activé.
	*
	* @return {@code true} si le capteur est pressé (valeur {@code 1.0}),
	* 		  {@code false} sinon.
	*/
    public boolean detecterPression() { 
        // Récupère la mesure courante dans le tableau
        modePression.fetchSample(echantillonPression, 0);
        return echantillonPression[0] == 1.0f; 
    }

    // ==========================================
    // ===     PARTIE CAPTEUR DE COULEUR      ===
    // ==========================================

	/**
	* Calcule la distance entre deux triplets de couleurs RGB.
	* PLus la valeur est faibe, plus les deux couleurs sont proches.
	*
	* @param c1 premier triplet RGB
	* @param c2 deuxieme triplet RGB
	* @return la distance entre {@code c1} et {@code c2}
	*/
	public float distanceClr (float[] c1, float[] c2) {

			float dr = c1[0]-c2[0];//ecart sur le rouge
			float dg = c1[1]-c2[1];//ecart sur le vert
			float db = c1[2]-c2[2];//ecart sur le bleu
			return (float) Math.sqrt(dr*dr+dg*dg+db*db);
		} 


	/**
	* Identifie la coleur détéctée par le capteur en le comparant aux référence RGB connue.
	* @return le nom de la couleur correspondant, ou {@code "inconnu"} si la distance minimum
	*		  dépasse le seuil d'erreur autorisé
	*/
	public String getCouleur() {
			
			moyenne.fetchSample(mesure, 0);
		
			// Recherche la référence la plus proche de la mesure courante
			int meilleur = 0;
			float plusPetite=distanceClr(mesure,references[0]);

			for (int i = 1 ; i < noms.length; i++) {
				float d=distanceClr(mesure,references[i]);
				if (d < plusPetite) {
					plusPetite = d;
					meilleur = i;
				}
			}
			if (plusPetite > ERREUR) {
				return "inconnu";
			}
		return noms [meilleur];
		}


	// ==========================================
    // ===     PARTIE CAPTEUR DE DISTANCE     ===
    // ==========================================

    private EV3UltrasonicSensor cs = new EV3UltrasonicSensor(SensorPort.S4);

	/**
	* Mesure la distance entre le capteur à ultrason et l'obstacle situé devant.
	*
	* @return la distance mesurée en mètres
	*/
	public float distance() {
		 SampleProvider distance = cs.getDistanceMode();
		    float[] mesure = new float[1];
		    distance.fetchSample(mesure, 0);
		    return mesure[0];
	}

	/**
	* Ferme les trois capteurs (couleur, pression et ultrasons)
	*/
	public void fermer() {
		capteurCouleur.close();
		 capteurPression.close();
   		 cs.close();
	}

	/**
	* Programme de test en boucle affichant l'état du capteru de pression et le couleur
	* détecté jusqu'a l'appui sur le bouton Echap ({@link Boutton#ESCAPE}
	*
	* @param args argument de la ligne de commande (non utilisé)
	*/
	public static void main(String[] args) {
	System.out.println("Allumage des capteurs...");
        Capteur monCapteur = new Capteur();
        System.out.println("Prets (S3 et S2) !");
        
        // Boucle infinie jusqu'à appui sur le bouton Echap
        while (!Button.ESCAPE.isDown()) {
            
            boolean estPresse = monCapteur.detecterPression();
            String couleurVue = monCapteur.getCouleur();
            
            // Affiche les deux infos en même temps
            System.out.println("Bouton: " + estPresse + " | Coul: " + couleurVue);
            
            Delay.msDelay(300);
        }
        
        monCapteur.fermer();
    }
}
