import lejos.hardware.motor.EV3LargeRegulatedMotor;
import lejos.hardware.port.MotorPort;
import lejos.hardware.port.Port;
import lejos.robotics.chassis.Chassis;
import lejos.robotics.chassis.Wheel;
import lejos.robotics.chassis.WheeledChassis;
import lejos.robotics.navigation.MovePilot;
import lejos.utility.Delay; //testc



/**
 *Gère l'ensemble des déplacements, rotations, capteurs de direction et
 *actions de la pince du robot.
 */

public class Action {

	private final int SPEED = 300; // Vitesse de référence par défaut
	protected int cmpt = 0;
	private Chassis chassis ;
	private MovePilot pilot ;
	private int boussole = 0;
	private final EV3LargeRegulatedMotor moteurPince;
	private boolean pinceOuverte = false; // la pince doit être fermée au lancement du programme
	private final int VITESSE_OUVERTURE = 800;
	private final int ANGLE_OUVERTURE = 1300;
	private final int POSITION_SERRAGE_PALET = 98;
	private double dernierAngleRotation = 0;
	
	private EV3LargeRegulatedMotor m1;
	private EV3LargeRegulatedMotor m2;

	/**
	 *Initialise le robot avec les moteurs sur les ports
	 *{@link MotorPort#C} (gauche) et {@link MotorPort#B} (droit), et la pince
	 * sur le port {@link MotorPort#A}.
	 */
	public Action() {
		this(MotorPort.C,MotorPort.B);
	}

	/**
	 *initialise le châssis, le {@link MovePilot} et le moteur de la pince 
	 *sur les ports indiqués.
	 *la pince est considérée comme fermée et vide au démarrage.
	 *@param mG port moteur de la roue gauche 
	 *@param mD port moteur de la roue droite
	 */

	public Action(Port mG, Port mD) {
		EV3LargeRegulatedMotor m1 = new EV3LargeRegulatedMotor(mG);
		EV3LargeRegulatedMotor m2 = new EV3LargeRegulatedMotor(mD);

		moteurPince = new EV3LargeRegulatedMotor(MotorPort.A);
		moteurPince.resetTachoCount();

		Wheel motorG = WheeledChassis.modelWheel(m1, 56).offset(-60);
		Wheel motorD = WheeledChassis.modelWheel(m2, 56).offset(60);

		// traduit des centimétres ou des degrés géométriques en tours de moteur réels
		chassis = new WheeledChassis(new Wheel[]{ motorG, motorD }, WheeledChassis.TYPE_DIFFERENTIAL);
		
		//calcule automatiquement la vitesse et le nombre de tours exacts que chaque moteur doit effectuer
		pilot = new MovePilot(chassis);
	}

	
	// ==========================================
	// ================BOUSSOLE==================
	// ==========================================
	private boolean rotationAsyncEnCours = false;
	private final double COEFFICIENT_ROTATION_ASYNC = 0.89;

	/**
	*Retourne l'orientation actuelle du robot enregistrée par la boussole logicielle
	*
	*@return l'angle courant en degrés, compris entre 0 et 359
	*/
	public int getBoussole() {
		return boussole;
	}

	/**
	 * Actualise la boussole à partir de la rotation mesurée par le pilote
	 *lorsqu'une rotation asynchrone est en cours, puis désactive l'état asynchrone.
	 */
	private void terminerRotationAsync() {
		if (!rotationAsyncEnCours) {
			return;
		}

		double angleLu = pilot.getMovement().getAngleTurned();

		// Conserve la dernière mesure si la lecture finale revient à zéro.
		if (angleLu != 0) {
			dernierAngleRotation = angleLu;
		}

		int angleParcouru = (int) Math.round(
				dernierAngleRotation / COEFFICIENT_ROTATION_ASYNC);

		ajouterboussole(angleParcouru);
		rotationAsyncEnCours = false;
	}

	// ----------------------------- Gestion Boussole -----------------------------
	/**
	*Met à jour l'orientation de la boussole en ajoutant une variation d'angle
	*et maintient le résultat entre 0 et 360 degrés.
	*
	*@param deltaAngle variation d'angle en degrés 
	*/
	public void ajouterboussole(int deltaAngle) {
		boussole = ((boussole + deltaAngle) % 360 + 360) % 360;
	}


	// ==========================================
	// === DEPLACEMENT  (Distance)      ===
	// ==========================================

	/*
	 *Fait avancer le robot d'une distance donnée en centimètres à une vitesse 
	 *spécifié. Interrompt toute rotaion asynchrone en cours avant le déplacement.
	 *
	 *@param d distance à parcourir en centimètres
	 *@param v vitesse linéaire appliquée au pilote
	 */
	public void avancer(double d, int v) {
		if (rotationAsyncEnCours) {
			stop();
		}
		// pilot.travel attend des millimètres, donc on multiplie les cm par 10
		pilot.setLinearSpeed(v);
		pilot.travel(d * 10);
	}

	/**
	 *Fait avancer le robot en continu à la vitesse indiquée.
	 *Interrompt toute rotation asynchrone en cours avant de démarrer l'avance continue.
	 *
	 *@param  speed vitesse linéaire continue à appliquer
	 */
	public void avancerSansFin(int speed) {
		if (rotationAsyncEnCours) {
			stop();
		}

		pilot.setLinearSpeed(speed);

		if (!pilot.isMoving()) {
			pilot.forward();
		}
	}

	/**
	 * Fait reculer le robot d'une distance donnée en centimètres.
	 *Interrompt toute rotation asynchrone en cours avant le recul.
	 *
	 *@param d distance de recul en centimètres
	 */
	public void reculer(double d) {
		if (rotationAsyncEnCours) {
			stop();
		}
		// pilot.travel attend des millimètres, donc on multiplie les cm par 10
		pilot.travel(-d * 10);
	}

	// ==========================================
	// ================TOURNER===================        
	// ==========================================

	/*
	 * Fait pivoter le robot vers la droite d'un angle donné (avec facteur de
	 * correction) et met à jour la boussole.
	 */

	public void tournerD(int angle) {
		stop();
		pilot.setAngularSpeed(100);
		pilot.rotate(0.88*(double)angle);
		ajouterboussole(angle);
	}

	/*
	 * Fait pivoter le robot vers la gauche d'un angle donné (avec facteur de
	 * correction) et met à jour la boussole.
	 */
	public void tournerG(int angle) {
		stop();
		pilot.setAngularSpeed(100);
		pilot.rotate(-0.88*(double)angle);
		ajouterboussole(-angle);
	}

	/*
	 * Lance une rotation vers la gauche d'un angle donné sans bloquer l'exécution du programme.
	 */
	public void asyncTournerG(int angle) {
		stop();
		dernierAngleRotation = 0;

		pilot.setAngularSpeed(100);
		pilot.rotate(-COEFFICIENT_ROTATION_ASYNC * angle, true);
		rotationAsyncEnCours = true;
	}

	/*
	 * Lance une rotation vers la droite d'un angle donné sans bloquer l'exécution du programme.
	 */
	public void asyncTournerD(int angle) {
		stop();
		dernierAngleRotation = 0;

		pilot.setAngularSpeed(100);
		pilot.rotate(COEFFICIENT_ROTATION_ASYNC * angle, true);
		rotationAsyncEnCours = true;
	}
	
	public void stop() {
		// Lecture avant stop(), qui peut modifier les informations du mouvement.
		terminerRotationAsync();
		pilot.stop();
	}

	public boolean isMoving() {
		if (rotationAsyncEnCours) {
			double angleLu = pilot.getMovement().getAngleTurned();

			if (angleLu != 0) {
				dernierAngleRotation = angleLu;
			}
		}

		boolean enMouvement = pilot.isMoving();

		if (!enMouvement) {
			terminerRotationAsync();
		}

		return enMouvement;
	}
	// ==========================================
	// ================PINCE=====================      
	// ==========================================

	/**
	 * Ouvre la pince sans attendre la fin du mouvement.
	 */
	public void ouvrirPinceAsync() {
		if (pinceOuverte) {
			return;
		}

		moteurPince.setSpeed(VITESSE_OUVERTURE);
		moteurPince.rotateTo(ANGLE_OUVERTURE, true);
		pinceOuverte = true;
		cmpt ++;
	}

	/**
	 * Ouvre la pince et attend la fin du mouvement.
	 */
	public void ouvrirPince() {
		ouvrirPinceAsync();
		moteurPince.waitComplete();
	}

	/**
	 * Ferme avec palet a 98 degres, ou sans palet a zero.
	 */
	public void serrerPince(boolean avecPalet) {
		moteurPince.waitComplete();
		moteurPince.setSpeed(600);

		if (avecPalet) {
			moteurPince.rotateTo(POSITION_SERRAGE_PALET);
		} else {
			moteurPince.rotateTo(0);
		}

		pinceOuverte = false;
	}

	/**
	 * Ferme completement la pince sans palet.
	 */
	public void serrerPince() {
		serrerPince(false);
	}

	/**
	 * Renvoie la position du moteur pour les tests.
	 */
	public int getPositionPince() {
		return moteurPince.getTachoCount();
	}

	// Comportement intelligent de dépôt : avance en continu jusqu'à la ligne blanche,
	public void lacher(Capteur capteurs) {
		// 1. Le robot avance en continu vers la ligne
		pilot.forward();

		// 2. On attend d'arriver sur le blanc
		while(!capteurs.getCouleur().equals("blanc")) {
			// Rien dans la boucle, le robot avance tout seul
		}

		// 3. On s'arrête sur la ligne
		pilot.stop();

		// 4. On appelle juste ta méthode existante !
		ouvrirPince();
	}
	public void courbeS(boolean versDroite, int angle, double rayonMm) {
		if (rotationAsyncEnCours) {
			stop();
		}
		final double CORRECTION = 0.88;    
		int sens = versDroite ? 1 : -1;     // même idée que tournerD : on part vers la droite si true
		pilot.setLinearSpeed(400);
		// 1re courbe : le robot s'écarte (il se met en biais de "angle" degrés)
		pilot.arc(sens * rayonMm, CORRECTION * angle);
		// 2e courbe : même arc dans l'autre sens, le robot se redresse
		pilot.arc(-sens * rayonMm, CORRECTION * angle);
		// pas de ajouterboussole : le robot finit avec le même cap qu'au départ
	}
	
}
