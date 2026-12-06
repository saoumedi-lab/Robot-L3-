import java.util.ArrayList;

import lejos.hardware.Button;
import lejos.utility.Delay;

public class robotDeFou {

	private static Action robot;
	private static Capteur capteur;
	private static boolean avecPalet = false;
	private static final int OK = 0;
	private static final int ARRET_BOUTON = 1;
	private static final int ARRET_CONTACT = 2;

	public static void initialiser(Action action, Capteur capteurs) {
		robot = action;
		capteur = capteurs;
	}

	// ----------------------------- Scanner -----------------------------
	public static int scanner(Action robot, Capteur capteur, ArrayList<Float> liste) {

		liste.clear();

		try {
			robot.asyncTournerG(360, 100);

			// Attend le demarrage effectif sans perdre de mesures
			while (!robot.isMoving() && !Button.ESCAPE.isDown()) {
				Delay.msDelay(5);
			}

			while (robot.isMoving()) {
				if (Button.ESCAPE.isDown()) {
					return ARRET_BOUTON;
				}

				if (capteur.detecterPression()) {
					return ARRET_CONTACT;
				}

				float distance = capteur.distance();
				liste.add(distance);
				System.out.println(distance);
				Delay.msDelay(10);
			}

			return OK;

		} finally {
			robot.stop();
		}
	}
	// ----------------------------- Analyser -----------------------------

	public static boolean analyser() {
		return analyser(false);
	}

	public static boolean analyser(boolean ignorerArriere) {
		if (avecPalet) {
			return true;
		}

		ArrayList<Float> liste = new ArrayList<Float>();
		int resultat = scanner(robot, capteur, liste);

		System.out.println("Scan : code=" + resultat
				+ " | mesures=" + liste.size());

		if (resultat != OK
				|| liste.isEmpty()
				|| Button.ESCAPE.isDown()) {
			return false;
		}

		float[] tab = new float[liste.size()];
		for (int i = 0; i < liste.size(); i++) {
			tab[i] = liste.get(i);
		}

		ArrayList<Integer> candidats = detecterTousLesPalets(tab);
		System.out.println("Avant filtre : " + candidats);

		if (ignorerArriere) {
			for (int k = candidats.size() - 1; k >= 0; k--) {
				float angle =
						((float) candidats.get(k) / tab.length) * 360.0f;

				if (angle > 120 && angle < 240) {
					candidats.remove(k);
				}
			}
		}

		System.out.println("Apres filtre : " + candidats);

		int indexPalet = trouverPaletPlusProche(tab, candidats);

		if (indexPalet < 0 || Button.ESCAPE.isDown()) {
			System.out.println("Aucun palet detecte.");
			return false;
		}

		float distanceCible = tab[indexPalet];
		float anglePalet =
				((float) indexPalet / tab.length) * 360.0f;

		System.out.println("Cible : dist=" + Math.round(distanceCible * 100) + " cm"
				+ " | angle=" + Math.round(anglePalet) + " deg");

		// Rotation directe vers le palet (le scan a tourne vers la gauche)
		if (anglePalet <= 180.0f) {
			int angleG = Math.round(anglePalet);
			if (angleG > 0) {
				robot.tournerG(angleG);
			}
		} else {
			int angleD = Math.round(360.0f - anglePalet);
			if (angleD > 0) {
				robot.tournerD(angleD);
			}
		}

		if (Button.ESCAPE.isDown()) {
			return false;
		}

		// Approche adaptative avec recentrage droite-gauche
		return centrerEtAvancer(distanceCible);
	}

	// ----------------------------- detecterTousLesPalets -----------------------------	
	public static ArrayList<Integer> detecterTousLesPalets(
			float[] tabOriginal) {

		ArrayList<Integer> paletsValides = new ArrayList<Integer>();

		if (tabOriginal.length == 0) {
			return paletsValides;
		}

		float[] tab = new float[tabOriginal.length];
		System.arraycopy(tabOriginal, 0, tab, 0, tabOriginal.length);

		// Conserve les distances entre 10 et 105 cm
		for (int i = 0; i < tab.length; i++) {
			if (tab[i] <= 0.10f || tab[i] >= 1.05f) {
				tab[i] = -1.0f;
			}
		}

		// Seuils proportionnels au nombre total de mesures (independant de la vitesse du CPU)
		int largeurMin = Math.max(3, Math.round(tab.length * 0.025f)); // ~9 degres minimum
		int largeurMax = Math.max(15, Math.round(tab.length * 0.22f));  // ~80 degres maximum (palet proche)

		float tolerance = 0.08f;

		while (true) {
			float distMin = Float.POSITIVE_INFINITY;
			int indexMin = -1;

			for (int i = 0; i < tab.length; i++) {
				if (tab[i] > 0.10f && tab[i] < 1.05f && tab[i] < distMin) {
					distMin = tab[i];
					indexMin = i;
				}
			}

			if (indexMin == -1) {
				break;
			}

			int indexDebut = indexMin;
			int indexFin = indexMin;

			while (indexDebut > 0
					&& tab[indexDebut - 1] > 0
					&& Math.abs(tab[indexDebut - 1] - distMin) <= tolerance) {
				indexDebut--;
			}

			while (indexFin < tab.length - 1
					&& tab[indexFin + 1] > 0
					&& Math.abs(tab[indexFin + 1] - distMin) <= tolerance) {
				indexFin++;
			}

			int largeurSignal = indexFin - indexDebut + 1;
			boolean largeurCorrecte = largeurSignal >= largeurMin && largeurSignal <= largeurMax;

			boolean creuxVisible = false;
			if (indexDebut > 0 && indexFin < tabOriginal.length - 1) {
				float avant = tabOriginal[indexDebut - 1];
				float apres = tabOriginal[indexFin + 1];
				float marge = 0.04f;

				creuxVisible = avant >= tabOriginal[indexDebut] + marge
						&& apres >= tabOriginal[indexFin] + marge;
			}

			if (largeurCorrecte && creuxVisible) {
				int indexCentre = (indexDebut + indexFin) / 2;
				paletsValides.add(indexCentre);
			}

			for (int i = indexDebut; i <= indexFin; i++) {
				tab[i] = -1.0f;
			}
		}

		return paletsValides;
	}
	
	// ---------------------- Trouver le palet le plus proche ----------------------

	public static int trouverPaletPlusProche(float[] tabOriginal,ArrayList<Integer> candidats) {

		if (candidats.isEmpty()) {
			return -1;
		}

		int indexPlusProche = candidats.get(0);
		float distPlusProche = tabOriginal[indexPlusProche];

		for (int i = 1; i < candidats.size(); i++) {
			int indexActuel = candidats.get(i);
			float distActuelle = tabOriginal[indexActuel];

			if (distActuelle < distPlusProche) {
				distPlusProche = distActuelle;
				indexPlusProche = indexActuel;
			}
		}

		return indexPlusProche;
	}

	// ---------------------- Avancer et prendre un palet ----------------------

	public static void avancerEtPrendrePalet() {
		try {
			robot.ouvrirPince();
			robot.avancerSansFin(200);

			if (Button.ESCAPE.isDown()) {
				return;
			}

			while (!capteur.detecterPression()
					&& !Button.ESCAPE.isDown()) {

				Delay.msDelay(20);
			}

			robot.stop();

			if (!Button.ESCAPE.isDown()) {
				robot.serrerPince(true);
				avecPalet = true;
			}

			Delay.msDelay(500);

		} finally {
			robot.stop();
		}
	}

	// ---------------------- Centrer et avancer lent et precis ----------------------

		public static boolean centrerEtAvancer(float distInitialeMetres) {
			final int VITESSE_AVANCE_LENTE = 150; // Avance lente (150 mm/s) pour eviter le patinage

			try {
				if (Button.ESCAPE.isDown()) {
					return false;
				}

				// 1. Premier balayage lent et precis pour verrouiller le milieu du creux
				float distance = sondeDroiteGauche(distInitialeMetres, 30);
				if (distance < 0 && !Button.ESCAPE.isDown()) {
					distance = sondeDroiteGauche(distInitialeMetres, 45);
				}
				if (distance < 0 || Button.ESCAPE.isDown()) {
					System.out.println("Echec centrage initial.");
					return false;
				}

				float distCm = distance * 100.0f;
				System.out.println("Centre OK : " + Math.round(distCm) + " cm");

				// CAS 1 : Distance <= 40 cm -> deja centre et proche, prise directe
				if (distCm <= 40.0f) {
					System.out.println("<= 40 cm : prise directe.");
					avancerEtPrendrePalet();
					return avecPalet;
				}

				// CAS 2 : Distance entre 40 cm et 80 cm -> avance moitie + 2e centrage lent + prise
				if (distCm <= 80.0f) {
					double moitieCm = distCm / 2.0;
					System.out.println("40-80 cm : avance 1/2 (" + Math.round(moitieCm) + " cm)");

					robot.avancer(moitieCm, VITESSE_AVANCE_LENTE);
					if (Button.ESCAPE.isDown()) {
						return false;
					}

					float distEstimee = (float) ((distCm - moitieCm) / 100.0);
					float dist2 = sondeDroiteGauche(distEstimee, 28);
					if (dist2 > 0) {
						distance = dist2;
					} else {
						distance = distEstimee;
					}

					if (Button.ESCAPE.isDown()) {
						return false;
					}

					System.out.println("2e centrage OK -> prise.");
					avancerEtPrendrePalet();
					return avecPalet;
				}

				// CAS 3 : Distance > 80 cm -> 1/3 + centrage lent + 1/3 + centrage fin + prise
				double unTiersCm = distCm / 3.0;
				System.out.println("> 80 cm : palier 1/3 (" + Math.round(unTiersCm) + " cm)");

				robot.avancer(unTiersCm, VITESSE_AVANCE_LENTE);
				if (Button.ESCAPE.isDown()) {
					return false;
				}

				// Recentrage lent apres le 1er tiers
				float distRestanteEstimee = (float) ((distCm - unTiersCm) / 100.0);
				float distApresTiers1 = sondeDroiteGauche(distRestanteEstimee, 28);
				if (distApresTiers1 < 0 && !Button.ESCAPE.isDown()) {
					distApresTiers1 = sondeDroiteGauche(distRestanteEstimee, 40);
				}
				if (distApresTiers1 > 0) {
					distance = distApresTiers1;
				} else {
					distance = distRestanteEstimee;
				}

				if (Button.ESCAPE.isDown()) {
					return false;
				}

				// Avance du 2e tiers (en gardant au moins 22 cm devant le palet pince fermee)
				double deuxiemePasCm = Math.min(unTiersCm, Math.max(0, (distance * 100.0) - 22.0));
				if (deuxiemePasCm > 2.0) {
					System.out.println("Palier 2/3 (" + Math.round(deuxiemePasCm) + " cm)");
					robot.avancer(deuxiemePasCm, VITESSE_AVANCE_LENTE);
					distance -= (float) (deuxiemePasCm / 100.0);
				}

				if (Button.ESCAPE.isDown()) {
					return false;
				}

				// Dernier micro-centrage rapide avant ouverture des pinces
				float distFinale = sondeDroiteGauche(distance, 22);
				if (distFinale > 0) {
					distance = distFinale;
				}

				System.out.println("Dernier tiers -> prise.");
				avancerEtPrendrePalet();
				return avecPalet;

			} finally {
				robot.stop();
			}
		}

		// ---------------------- Sonde lente avec detection de creux ----------------------

		private static float sondeDroiteGauche(float distAttendue, int angleMax) {
			if (Button.ESCAPE.isDown()) {
				return -1.0f;
			}

			final int VITESSE_BALAYAGE_LENTE = 45; // Rotation lente = haute densite de points
			final float TOLERANCE_FOND_CREUX = 0.05f; // Variation max au fond du creux (5 cm)
			final float MARGE_BORDS_CREUX = 0.035f;   // Remontee mini gauche et droite (3.5 cm)

			// Se place au bord gauche du secteur
			robot.tournerG(angleMax);
			Delay.msDelay(80); // Stabilise le robot avant de mesurer

			ArrayList<Float> mesures = new ArrayList<Float>();
			int amplitude = 2 * angleMax;

			// Balaie lentement vers la droite
			robot.asyncTournerD(amplitude, VITESSE_BALAYAGE_LENTE);
			while (!robot.isMoving() && !Button.ESCAPE.isDown()) {
				Delay.msDelay(5);
			}

			try {
				while (robot.isMoving() && !Button.ESCAPE.isDown()) {
					mesures.add(capteur.distance());
					Delay.msDelay(12);
				}
			} finally {
				robot.stop();
			}

			int n = mesures.size();
			if (n < 5 || Button.ESCAPE.isDown()) {
				return -1.0f;
			}

			// Copie de travail pour isoler les creux candidats
			float[] tab = new float[n];
			for (int i = 0; i < n; i++) {
				float d = mesures.get(i);
				// Filtre les lectures invalides et celles trop eloignees de la distance attendue (±18 cm)
				if (d <= 0.12f || Float.isNaN(d) || Float.isInfinite(d)
						|| Math.abs(d - distAttendue) > 0.18f) {
					tab[i] = -1.0f;
				} else {
					tab[i] = d;
				}
			}

			int meilleurDebut = -1;
			int meilleureFin = -1;
			float meilleureDistMin = Float.POSITIVE_INFINITY;

			while (true) {
				float distMin = Float.POSITIVE_INFINITY;
				int indexMin = -1;

				for (int i = 0; i < n; i++) {
					if (tab[i] > 0 && tab[i] < distMin) {
						distMin = tab[i];
						indexMin = i;
					}
				}

				if (indexMin == -1) {
					break;
				}

				// Etend le plateau du fond du creux a gauche et a droite
				int debut = indexMin;
				int fin = indexMin;

				while (debut > 0 && tab[debut - 1] > 0
						&& Math.abs(tab[debut - 1] - distMin) <= TOLERANCE_FOND_CREUX) {
					debut--;
				}
				while (fin < n - 1 && tab[fin + 1] > 0
						&& Math.abs(tab[fin + 1] - distMin) <= TOLERANCE_FOND_CREUX) {
					fin++;
				}

				int largeur = fin - debut + 1;

				// Verifie la presence d'un creux visible (bords gauche et droite plus eloignes)
				boolean creuxGauche = false;
				for (int g = debut - 1; g >= Math.max(0, debut - 4); g--) {
					float dg = mesures.get(g);
					if (!Float.isNaN(dg) && dg >= distMin + MARGE_BORDS_CREUX) {
						creuxGauche = true;
						break;
					}
				}

				boolean creuxDroite = false;
				for (int d = fin + 1; d <= Math.min(n - 1, fin + 4); d++) {
					float dd = mesures.get(d);
					if (!Float.isNaN(dd) && dd >= distMin + MARGE_BORDS_CREUX) {
						creuxDroite = true;
						break;
					}
				}

				// Retient le creux valide le plus proche
				if (largeur >= 3 && debut > 0 && fin < n - 1 && creuxGauche && creuxDroite) {
					if (distMin < meilleureDistMin) {
						meilleureDistMin = distMin;
						meilleurDebut = debut;
						meilleureFin = fin;
					}
				}

				// Efface ce groupe pour tester un eventuel autre creux
				for (int k = debut; k <= fin; k++) {
					tab[k] = -1.0f;
				}
			}

			// Aucun creux valide trouve : revient a la position centrale de depart
			if (meilleurDebut == -1) {
				robot.tournerG(angleMax);
				return -1.0f;
			}

			// Calcule le milieu exact du creux et ramene le robot face a ce centre
			float milieu = (meilleurDebut + meilleureFin) / 2.0f;
			float angleDepuisGauche = ((milieu + 0.5f) / n) * amplitude;
			int retourGauche = Math.round(amplitude - angleDepuisGauche);

			System.out.println("Creux [" + meilleurDebut + ".." + meilleureFin + "/" + n
					+ "] dist=" + Math.round(meilleureDistMin * 100) + "cm -> retG=" + retourGauche);

			if (retourGauche > 0) {
				robot.tournerG(retourGauche);
			}

			return meilleureDistMin;
		}
		
		// ----------------------------- Debut -----------------------------

		public static void debut(int bouton) {
		avancerEtPrendrePalet();


		boolean vaAGauche = (bouton != Button.ID_RIGHT);


		robot.courbeS(!vaAGauche, 30, 1000);   


		// Sprint et depose du 1er palet
		robot.avancer(101, 500);                
		robot.ouvrirPince();
		avecPalet = false;
		Delay.msDelay(300);
		robot.reculer(10);
		robot.serrerPince();
		faceAuTerrain();
		analyser(true);
		robot.stop();
	}

	// ---------------------- Revenir a l'axe ----------------------

	public static void revenirAxe() {
		int cap = robot.getBoussole();

		if (cap > 180) {
			robot.tournerD(360 - cap);
		} else if (cap > 0) {
			robot.tournerG(cap);
		}
	}

	// ---------------------- Deposer un palet ----------------------

	public static void deposerPalet() {
		long limite = System.currentTimeMillis() + 10000;

		robot.avancerSansFin(200);

		while (!Button.ESCAPE.isDown()
				&& !capteur.getCouleur().equals("blanc")
				&& System.currentTimeMillis() < limite) {

			Delay.msDelay(20);
		}

		robot.stop();

		robot.avancer(15, 250);
		robot.ouvrirPince();
		avecPalet = false;

		robot.reculer(15);
		robot.serrerPince(false);
	}

	// ---------------------- Face au terrain ----------------------

	public static void faceAuTerrain() {
		int ecart = (180 - robot.getBoussole() + 360) % 360;

		if (ecart > 180) {
			robot.tournerG(360 - ecart);
		} else if (ecart > 0) {
			robot.tournerD(ecart);
		}
	}
	
	// ---------------------- Surveiller les obstacles ----------------------

		public static void surveillerObstacle() {
			final float distanceArret = 0.20f;

			try {
				while (!Button.ESCAPE.isDown()) {
					float distance = capteur.distance();

					if (distance <= 0 || Float.isNaN(distance)) {
						System.out.println(
								"Mesure invalide : arret.");
						return;
					}

					if (distance <= distanceArret) {
						System.out.println(
								"Obstacle a "
										+ distance * 100 + " cm : arret.");
						return;
					}

					Delay.msDelay(20);
				}
			} finally {
				robot.stop();
			}
		}
		
	// ---------------------- Chercher palets apres debut ----------------------

	public static void chercherPaletsApresDebut() {
		int echecs = 0;
		final double DISTANCE_REPOSITIONNEMENT = 100.0;

		try {
			faceAuTerrain();

			while (!Button.ESCAPE.isDown()) {
				System.out.println("Recherche d'un nouveau palet...");

				boolean priseReussie = analyser(true);

				if (Button.ESCAPE.isDown()) {
					return;
				}

				if (!priseReussie || !avecPalet) {
					echecs++;
					System.out.println("Recherche echouee : " + echecs + "/3");

					if (echecs >= 3) {
						System.out.println("Repositionnement au cap 180.");
						faceAuTerrain();
						if (Button.ESCAPE.isDown()) {
							return;
						}
						robot.avancer(DISTANCE_REPOSITIONNEMENT, 200);
						echecs = 0;
					} else {
						robot.tournerD(30);
					}
					continue;
				}

				echecs = 0;
				System.out.println("Palet pris : retour vers la cage.");
				revenirAxe();

				if (Button.ESCAPE.isDown()) {
					return;
				}

				deposerPalet();

				if (Button.ESCAPE.isDown()) {
					return;
				}

				faceAuTerrain();
			}
		} finally {
			robot.stop();
		}
	}

	
	
//-------------	faireTrajet-------------
public static void faireTrajet() {
	    
	    try {
	       
	    	avancerEtPrendrePalet();

	        if (Button.ESCAPE.isDown()) return;
				robot.tournerD(45);

			robot.avancer(30, 250);

	        if (Button.ESCAPE.isDown()) return;
				robot.tournerG(45);
			

			robot.avancer(180, 500);
			robot.ouvrirPince();
			avecPalet = false;

			Delay.msDelay(300);

			robot.reculer(10);
			robot.serrerPince();

	        if (Button.ESCAPE.isDown()) return;
	        robot.tournerG(90);

	        if (Button.ESCAPE.isDown()) return;
	        robot.avancer(20, 200);

	        if (Button.ESCAPE.isDown()) return;
	        robot.tournerG(85);

	    } finally {
	        robot.stop();
	    }
	}

	
	public static void recupererPaletsRestants() {
		   try {
		       // Oriente le robot vers le terrain, a l'oppose du but adverse.
		       faceAuTerrain();

		       // Cherche le candidat le plus proche, le prend et le depose.
		       chercherPaletsApresDebut();

		   } finally {
		       robot.stop();
		   }
		}
	
	
	//-------------automatePremiersPalets----------------------
	public static void automatePremiersPalets() {
	    int etape = 1;

	    try {
	        while (etape <= 32 && !Button.ESCAPE.isDown()) {
	            System.out.println("Etape : " + etape);

	            switch (etape) {
	                // Premier palet
	                case 1:
	                    robot.ouvrirPince();
	                    break;

	                case 2:
	                    robot.avancer(45, 250);
	                    break;

	                case 3:
	                    robot.serrerPince(true);
	                    avecPalet = true;
	                    break;

	                case 4:
	                    robot.tournerD(90);
	                    break;

	                case 5:
	                    robot.avancer(25, 200);
	                    break;

	                case 6:
	                    robot.tournerG(90);
	                    break;

	                case 7:
	                    robot.avancer(195, 250);
	                    break;

	                case 8:
	                    robot.ouvrirPince();
	                    avecPalet = false;
	                    break;

	                case 9:
	                    robot.reculer(10);
	                    break;

	                case 10:
	                    robot.serrerPince(false);
	                    break;

	                // Deuxieme palet
	                case 11:
	                    robot.tournerG(90);
	                    break;

	                case 12:
	                    robot.avancer(25, 200);
	                    break;

	                case 13:
	                    robot.tournerG(90);
	                    break;

	                case 14:
	                    robot.ouvrirPince();
	                    break;

	                case 15:
	                    robot.avancer(35, 200);
	                    break;

	                case 16:
	                    robot.serrerPince(true);
	                    avecPalet = true;
	                    break;

	                case 17:
	                    robot.tournerD(180);
	                    break;

	                case 18:
	                    robot.avancer(40, 200);
	                    break;

	                case 19:
	                    robot.ouvrirPince();
	                    avecPalet = false;
	                    break;

	                case 20:
	                    robot.reculer(10);
	                    break;

	                case 21:
	                    robot.serrerPince(false);
	                    break;

	                // Troisieme palet
	                case 22:
	                    robot.tournerD(180);
	                    break;

	                case 23:
	                    robot.avancer(30, 200);
	                    break;

	                case 24:
	                    robot.ouvrirPince();
	                    break;

	                case 25:
	                    robot.avancer(60, 200);
	                    break;

	                case 26:
	                    robot.serrerPince(true);
	                    avecPalet = true;
	                    break;

	                case 27:
	                    robot.tournerD(180);
	                    break;

	                case 28:
	                    robot.avancer(100, 200);
	                    break;

	                case 29:
	                    robot.ouvrirPince();
	                    avecPalet = false;
	                    break;

	                case 30:
	                    robot.reculer(10);
	                    break;

	                case 31:
	                    robot.serrerPince(false);
	                    break;

	                case 32:
                   robot.tournerD(170);
                   break;
               case 33:
                   robot.avancer(35, 200);
                   break;
               case 34:
                   robot.ouvrirPince();
                   avecPalet = false;
                   break;
               case 35:
                   robot.avancer(25, 200);
                   break;
               case 36:
                   robot.serrerPince(true);
                   avecPalet = true;
                   break;
               case 37:
                   robot.tournerG(100);
                   break;
               case 38:
                   robot.ouvrirPince();
                   avecPalet = false;
                   break;

               case 39:
                   robot.reculer(10);
                   break;

               case 40:
                   robot.serrerPince(false);
                   break;
               case 41:
                   System.out.println("Fin de la sequence des trois palets.");
                   break;
           }

           etape++;
       }
   } finally {
       robot.stop();
   }
}
	

	// ---------------------- Main : une seule prise ----------------------

	public static void main(String[] args) {
	   Action action = new Action();
	   Capteur capteurs = new Capteur();

	   initialiser(action, capteurs);
	   avecPalet = false;

	   try {
	       System.out.println("Pince fermee et vide au depart.");
	       System.out.println("ENTER pour commencer.");

	       Button.ENTER.waitForPressAndRelease();

	       if (Button.ESCAPE.isDown()) {
	           return;
	       }

	       // Recuperation des trois premiers palets.
	       automatePremiersPalets();

	       if (Button.ESCAPE.isDown()) {
	           return;
	       }

	       // Recherche et depose des palets restants.
	       recupererPaletsRestants();

	   } finally {
	       action.stop();
	       capteurs.fermer();
	   }
	}

	/*public static void main(String[] args) {
	   Action action = new Action();
	   Capteur capteurs = new Capteur();

	   initialiser(action, capteurs);
	   avecPalet = false;

	   try {
	       System.out.println("TEST : automate premiers palets.");
	       System.out.println("Pince fermee et vide au depart.");
	       System.out.println("Robot dans sa position de depart.");
	       System.out.println("ENTER pour commencer.");

	       Button.ENTER.waitForPressAndRelease();

	       if (!Button.ESCAPE.isDown()) {
	           automatePremiersPalets();
	       }

	       System.out.println("Fin de l'automate.");

	   } finally {
	       action.stop();
	       capteurs.fermer();
	   }
	}*/
	}
