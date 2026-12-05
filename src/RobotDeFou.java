import java.util.ArrayList;

import lejos.hardware.Button;
import lejos.utility.Delay;

public class RobotDeFou {

	private static Action robot;
	private static Capteur capteur;
	private static boolean avecPalet = false;
	private static boolean deplacementPendantApproche = false;
	private static final int OK = 0;
	private static final int ARRET_BOUTON = 1;
	private static final int ARRET_CONTACT = 2;

	public static void initialiser(Action action, Capteur capteurs) {
		robot = action;
		capteur = capteurs;
	}

	// ----------------------------- Scanner -----------------------------

	public static int scanner(
			Action robot,
			Capteur capteur,
			ArrayList<Float> liste) {

		liste.clear();

		try {
			robot.asyncTournerG(360);

			while (robot.isMoving()) {
				if (Button.ESCAPE.isDown()) {
					return ARRET_BOUTON;
				}

				if (capteur.detecterPression()) {
					return ARRET_CONTACT;
				}

				float distance = capteur.distance();
				liste.add(distance);

				System.out.println(
						"Distance : " + distance * 100 + " cm");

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
   // Ne pas rechercher un nouveau palet si on en transporte deja un.
   if (avecPalet) {
       return true;
   }

   // Direction correspondant au debut du scan.
   int capDepartScan = robot.getBoussole();

   ArrayList<Float> liste = new ArrayList<Float>();
   int resultat = scanner(robot, capteur, liste);

   System.out.println("Code scan : " + resultat
           + " | mesures : " + liste.size());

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

   System.out.println("Palets avant filtre : " + candidats);

   if (ignorerArriere) {
       for (int k = candidats.size() - 1; k >= 0; k--) {
           float angle =
                   ((float) candidats.get(k) / tab.length) * 360.0f;

           if (angle > 120 && angle < 240) {
               candidats.remove(k);
           }
       }
   }

   System.out.println("Palets apres filtre : " + candidats);

   while (!candidats.isEmpty() && !Button.ESCAPE.isDown()) {
       int indexPalet = trouverPaletPlusProche(tab, candidats);

       if (indexPalet < 0) {
           return false;
       }

       // Retire ce candidat pour ne pas le retester ensuite.
       candidats.remove(Integer.valueOf(indexPalet));

       float anglePalet =
               ((float) indexPalet / tab.length) * 360.0f;

       // Le scan tourne a gauche : son angle diminue la boussole.
       int capCible = ((capDepartScan - Math.round(anglePalet))
               % 360 + 360) % 360;

       // Rotation depuis la direction ACTUELLE du robot.
       int ecartDroite =
               (capCible - robot.getBoussole() + 360) % 360;

       System.out.println("Cible : index=" + indexPalet
               + " | distance=" + tab[indexPalet] * 100 + " cm"
               + " | angle scan=" + anglePalet);

       if (ecartDroite > 180) {
           robot.tournerG(360 - ecartDroite);
       } else if (ecartDroite > 0) {
           robot.tournerD(ecartDroite);
       }

       if (Button.ESCAPE.isDown()) {
           return false;
       }

       deplacementPendantApproche = false;

       boolean resultatCentrage =
               centrerEtAvancer(tab[indexPalet]);

       System.out.println("Resultat centrage : " + resultatCentrage);
       System.out.println("Avec palet : " + avecPalet);

       if (resultatCentrage && avecPalet) {
           return true;
       }

       if (Button.ESCAPE.isDown()) {
           return false;
       }

       if (deplacementPendantApproche) {
           System.out.println(
                   "Robot deplace : nouveau scan necessaire.");
           return false;
       }

       System.out.println(
               "Candidat rejete : essai du suivant.");
   }

   System.out.println("Aucun candidat restant.");
   return false;
}

	// ---------------------- Detecter tous les palets ----------------------

	public static ArrayList<Integer> detecterTousLesPalets(
			float[] tabOriginal) {

		ArrayList<Integer> paletsValides = new ArrayList<Integer>();

		float[] tab = new float[tabOriginal.length];

		System.arraycopy(
				tabOriginal, 0, tab, 0, tabOriginal.length);

		// Conserve les distances strictement entre 32 et 95 cm.
		for (int i = 0; i < tab.length; i++) {
			if (tab[i] <= 0.15f || tab[i] >= 0.95f) {
				tab[i] = -1.0f;
			}
		}

		float tolerance = 0.10f;

		while (true) {
			float distMin = Float.POSITIVE_INFINITY;
			int indexMin = -1;

			for (int i = 0; i < tab.length; i++) {
				if (tab[i] > 0.15f
						&& tab[i] < 0.95f
						&& tab[i] < distMin) {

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
					&& Math.abs(tab[indexDebut - 1] - distMin)
					<= tolerance) {

				indexDebut--;
			}

			while (indexFin < tab.length - 1
					&& tab[indexFin + 1] > 0
					&& Math.abs(tab[indexFin + 1] - distMin)
					<= tolerance) {

				indexFin++;
			}

			int largeurSignal = indexFin - indexDebut + 1;

			boolean largeurCorrecte =
					largeurSignal >= 4 && largeurSignal <= 10;

					boolean creuxVisible = false;

					if (indexDebut > 0
							&& indexFin < tabOriginal.length - 1) {

						float avant = tabOriginal[indexDebut - 1];
						float apres = tabOriginal[indexFin + 1];
						float marge = 0.05f;

						creuxVisible =
								avant >= tabOriginal[indexDebut] + marge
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

	public static int trouverPaletPlusProche(
			float[] tabOriginal,
			ArrayList<Integer> candidats) {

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

	// ---------------------- Centrer et avancer ----------------------

	/*
public static boolean centrerEtAvancer(float distPalet) {
   final float DISTANCE_FIN = 0.30f;
   final double PAS_CM = (distPalet * 100.0) / 3.0;
   final long TEMPS_MAX = 30000;

   long debut = System.currentTimeMillis();
   float distance = distPalet;
   int numero = 0;

   try {
       while (!Button.ESCAPE.isDown()) {
           if (System.currentTimeMillis() - debut >= TEMPS_MAX) {
               System.out.println("Approche : temps limite atteint.");
               return false;
           }

           // Effectue au moins un centrage, meme si le palet est proche.
           if (distance <= DISTANCE_FIN && numero > 0) {
               System.out.println("Palet proche : fin du centrage.");
               break;
           }

           numero++;
           System.out.println("Centrage numero " + numero);

           float nouvelleDistance = sondeDroiteGauche(distance, 35);

           if (Button.ESCAPE.isDown()) {
               return false;
           }

           // Deuxieme tentative si le premier balayage echoue.
           if (nouvelleDistance < 0) {
               nouvelleDistance = sondeDroiteGauche(distance, 35);
           }

           if (nouvelleDistance < 0 || Button.ESCAPE.isDown()) {
               System.out.println("Palet perdu de vue.");
               return false;
           }

           distance = nouvelleDistance;

           if (distance <= DISTANCE_FIN) {
               System.out.println("Palet proche : fin du centrage.");
               break;
           }

           System.out.println("Distance : " + distance * 100 + " cm");

           // Limite le dernier pas pour atteindre le seuil de 30 cm.
           double pas = Math.min(
                   PAS_CM,
                   (distance - DISTANCE_FIN) * 100.0);
           deplacementPendantApproche = true;
           robot.avancer(pas, 250);
           robot.avancer(pas, 250);

           // Estimation pour le prochain balayage.
           distance -= (float) (pas / 100.0);
       }

       if (Button.ESCAPE.isDown()) {
           return false;
       }
       deplacementPendantApproche = true;
       avancerEtPrendrePalet();
       System.out.println("Approche finale et prise.");
       avancerEtPrendrePalet();

       return avecPalet;

   } finally {
       robot.stop();
   }
}*/
public static boolean centrerEtAvancer(float distPalet) {
final float DISTANCE_FIN = 0.30f;
final double PAS_CM = 5.0; //TODO Attention changement a tester (vl de base 5.0f)
final long TEMPS_MAX = 30000;

long debut = System.currentTimeMillis();
float distance = distPalet;
int numero = 0;

try {
while (!Button.ESCAPE.isDown()) {
if (System.currentTimeMillis() - debut >= TEMPS_MAX) {
System.out.println(
"Approche : temps limite atteint.");
return false;
}

// Ne plus balayer lorsque le palet est proche.
if (distance <= DISTANCE_FIN) {
System.out.println(
"Palet proche : fin du centrage.");
break;
}

numero++;
System.out.println("Centrage numero " + numero);

// Premier balayage : 25 degres de chaque cote.
float nouvelleDistance =
sondeDroiteGauche(distance, 25);

if (Button.ESCAPE.isDown()) {
return false;
}

// Deuxieme tentative plus large si necessaire.
if (nouvelleDistance < 0) {
nouvelleDistance =
sondeDroiteGauche(distance, 35);
}

if (nouvelleDistance < 0
|| Button.ESCAPE.isDown()) {

System.out.println("Palet perdu de vue.");
return false;
}

distance = nouvelleDistance;

if (distance <= DISTANCE_FIN) {
System.out.println(
"Palet proche : fin du centrage.");
break;
}

System.out.println(
"Distance : " + distance * 100 + " cm");

// Avance de 5 cm maximum avant de recentrer.
double pas = Math.min(
PAS_CM,
(distance - DISTANCE_FIN) * 100.0);

robot.avancer(pas, 250);

// Estimation pour le prochain balayage.
distance -= (float) (pas / 100.0);
}

if (Button.ESCAPE.isDown()) {
return false;
}

System.out.println("Approche finale et prise.");
avancerEtPrendrePalet();

return avecPalet;

} finally {
robot.stop();
}
}

	// ---------------------- Sonde droite-gauche ----------------------

	private static float sondeDroiteGauche(
			float distAttendue,
			int angleMax) {

		if (Button.ESCAPE.isDown()) {
			return -1.0f;
		}

		robot.tournerG(angleMax);

		ArrayList<Float> mesures = new ArrayList<Float>();
		int amplitude = 2 * angleMax;

		robot.asyncTournerD(amplitude);

		try {
			while (robot.isMoving()
					&& !Button.ESCAPE.isDown()) {

				mesures.add(capteur.distance());
				Delay.msDelay(10);
			}
		} finally {
			robot.stop();
		}

		if (mesures.isEmpty() || Button.ESCAPE.isDown()) {
			return -1.0f;
		}

		int meilleurDebut = -1;
		int meilleureFin = -1;
		float meilleurEcart = Float.POSITIVE_INFINITY;
		float meilleureDistance = -1.0f;

		int i = 0;

		while (i < mesures.size()) {
			float d = mesures.get(i);

			boolean valide =
					d > 0.12f
					&& !Float.isNaN(d)
					&& !Float.isInfinite(d)
					&& Math.abs(d - distAttendue) <= 0.08f;

					if (!valide) {
						i++;
						continue;
					}

					int debut = i;
					float somme = 0;
					float minimum = Float.POSITIVE_INFINITY;

					// Conserve un groupe de mesures consecutives.
					while (i < mesures.size()) {
						d = mesures.get(i);

						if (d <= 0.12f
								|| Float.isNaN(d)
								|| Float.isInfinite(d)
								|| Math.abs(d - distAttendue) > 0.08f) {
							break;
						}

						somme += d;
						minimum = Math.min(minimum, d);
						i++;
					}

					int fin = i - 1;
					int nombre = fin - debut + 1;

					// Ignore les mesures isolees.
					if (nombre >= 2) {
						float moyenne = somme / nombre;
						float ecart = Math.abs(moyenne - distAttendue);

						if (ecart < meilleurEcart) {
							meilleurEcart = ecart;
							meilleurDebut = debut;
							meilleureFin = fin;
							meilleureDistance = minimum;
						}
					}
		}

		if (meilleurDebut == -1) {
			robot.tournerG(angleMax);

			System.out.println(
					"Centrage : palet non retrouve.");

			return -1.0f;
		}
		System.out.println("Balayage : +/- " + angleMax
		        + " degres | mesures=" + mesures.size());

		System.out.println("Groupe choisi : " + meilleurDebut
		        + " a " + meilleureFin
		        + " | distance=" + meilleureDistance * 100 + " cm");
		// Un bord du signal manque : demander un balayage plus large.
		if (meilleurDebut == 0
				|| meilleureFin == mesures.size() - 1) {

			System.out.println(
					"Signal incomplet : balayage plus large requis.");

			robot.tournerG(angleMax);
			return -1.0f;
		}

		float milieu = (meilleurDebut + meilleureFin) / 2.0f;

		float angleDepuisGauche =
				((milieu + 0.5f) / mesures.size()) * amplitude;

		int retourGauche =
				Math.round(amplitude - angleDepuisGauche);

		System.out.println(
				"Groupe cible : "
						+ meilleurDebut + " a " + meilleureFin);

		System.out.println(
				"Retour gauche : " + retourGauche + " degres");

		robot.tournerG(retourGauche);

		return meilleureDistance;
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
		robot.serrerPince();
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

	// ---------------------- Recuperer les palets ----------------------

	public static void recupererLesPalets(long fin) {
		int echecs = 0;

		while (System.currentTimeMillis() < fin
				&& echecs < 3
				&& !Button.ESCAPE.isDown()) {

			if (!analyser(true)) {
				echecs++;
				faceAuTerrain();
				robot.avancer(20, 250);
				continue;
			}

			echecs = 0;

			revenirAxe();
			deposerPalet();
			faceAuTerrain();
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
	public static void chercherPaletsApresDebut() {
	    int echecs = 0;

	    // Distance de repositionnement, en cm.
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

	                System.out.println(
	                        "Recherche echouee : " + echecs + "/3");

	                if (echecs >= 3) {
	                    System.out.println("Repositionnement au cap 180.");

	                    faceAuTerrain();

	                    if (Button.ESCAPE.isDown()) {
	                        return;
	                    }

	                    robot.avancer(
	                            DISTANCE_REPOSITIONNEMENT, 200);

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
		robot = new Action();
		capteur = new Capteur();
		avecPalet = false;
		try {
			System.out.println("Robot face au camp adverse : cap 0.");
			System.out.println("GAUCHE (<) : depart gauche");
			System.out.println("ENTER      : depart milieu");
			System.out.println("DROITE (>) : depart droite");
			int bouton = Button.waitForAnyPress();
			if (bouton == Button.ID_ESCAPE) {
				return;
			}
			final long debutMatch = System.currentTimeMillis();
			final long DUREE_MATCH_MS = 149000L; // 2 min 29 s
			Thread chronoMatch = new Thread(new Runnable() {
				public void run() {
					System.out.println("[CHRONO] Demarre (2min29)");
					int dernierPalier = 0;
					while (true) {
						long ecouleMs = System.currentTimeMillis() - debutMatch;
						int ecouleSec = (int) (ecouleMs / 1000);
						if (ecouleSec > dernierPalier && (ecouleSec % 15 == 0 || ecouleSec >= 145)) {
							dernierPalier = ecouleSec;
							System.out.println("[CHRONO] " + ecouleSec + "s / 149s");
						}
						if (ecouleMs >= DUREE_MATCH_MS) {
							System.out.println("[CHRONO] 2min29 -> ARRET !");
							Thread stopMoteurs = new Thread(new Runnable() {
								public void run() {
									robot.stop();
								}
							});
							stopMoteurs.setDaemon(true);
							stopMoteurs.start();
							Delay.msDelay(150);
							System.exit(0);
						}
						Delay.msDelay(100);
					}
				}
			});
			chronoMatch.setDaemon(true);
			chronoMatch.start();
			if (Button.ESCAPE.isDown()) {
				return;
			}
			// Sequence des premiers palets selon le bouton presse
			debut(bouton);
			if (Button.ESCAPE.isDown()) {
				return;
			}
			// Depose le deuxieme palet s'il a ete pris
			if (avecPalet) {
				System.out.println("Retour et depose du deuxieme palet.");
				revenirAxe();
				if (Button.ESCAPE.isDown()) {
					return;
				}
				deposerPalet();
			} else {
				System.out.println("Deuxieme palet non recupere.");
			}
			if (Button.ESCAPE.isDown()) {
				return;
			}
			// Garantit l'orientation attendue par la boucle de recherche
			revenirAxe();
			if (Button.ESCAPE.isDown()) {
				return;
			}
			chercherPaletsApresDebut();
		} finally {
			robot.stop();
			capteur.fermer();
			System.out.println("Fin du programme.");
		}
	}
}
	
