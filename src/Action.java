import lejos.hardware.motor.EV3LargeRegulatedMotor;
import lejos.hardware.port.MotorPort;
import lejos.hardware.port.Port;
import lejos.robotics.chassis.Chassis;
import lejos.robotics.chassis.Wheel;
import lejos.robotics.chassis.WheeledChassis;
import lejos.robotics.navigation.MovePilot;

/**
 * Gère l'ensemble des déplacements, rotations, de l'estimation
 * de l'orientation et des actions de la pince du robot.
 */
public class Action {

    private Chassis chassis;
    private MovePilot pilot;
    private int boussole = 0;
    private final EV3LargeRegulatedMotor moteurPince;

    // La pince doit être fermée et vide au lancement du programme.
    private boolean pinceOuverte = false;

    private final int VITESSE_OUVERTURE = 800;
    private final int ANGLE_OUVERTURE = 1300;
    private final int POSITION_SERRAGE_PALET = 98;
    private double dernierAngleRotation = 0;

    /**
     * Initialise le robot avec les moteurs sur les ports
     * {@link MotorPort#C} (gauche) et {@link MotorPort#B} (droit),
     * et la pince sur le port {@link MotorPort#A}.
     */
    public Action() {
        this(MotorPort.C, MotorPort.B);
    }

    /**
     * Initialise le châssis, le {@link MovePilot} et le moteur
     * de la pince sur les ports indiqués.
     * La pince est considérée comme fermée et vide au démarrage.
     *
     * @param mG port moteur de la roue gauche
     * @param mD port moteur de la roue droite
     */
    public Action(Port mG, Port mD) {
        EV3LargeRegulatedMotor m1 = new EV3LargeRegulatedMotor(mG);
        EV3LargeRegulatedMotor m2 = new EV3LargeRegulatedMotor(mD);

        moteurPince = new EV3LargeRegulatedMotor(MotorPort.A);
        moteurPince.resetTachoCount();

        Wheel motorG = WheeledChassis.modelWheel(m1, 56).offset(-60);
        Wheel motorD = WheeledChassis.modelWheel(m2, 56).offset(60);

        // Modélise le châssis avec des dimensions exprimées en millimètres.
        chassis = new WheeledChassis(
                new Wheel[]{motorG, motorD},
                WheeledChassis.TYPE_DIFFERENTIAL);

        // Calcule les mouvements moteurs nécessaires aux déplacements demandés.
        pilot = new MovePilot(chassis);
    }

    // ==========================================
    // ================ BOUSSOLE =================
    // ==========================================

    private boolean rotationAsyncEnCours = false;
    private final double COEFFICIENT_ROTATION_ASYNC = 0.89;

    /**
     * Retourne l'orientation enregistrée par la boussole logicielle.
     *
     * @return l'angle courant en degrés, compris entre 0 et 359
     */
    public int getBoussole() {
        return boussole;
    }

    /**
     * Actualise la boussole à partir de la rotation mesurée par le pilote
     * lorsqu'une rotation asynchrone est en cours, puis désactive
     * l'état asynchrone.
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

    /**
     * Met à jour l'orientation de la boussole en ajoutant une variation
     * d'angle et maintient le résultat entre 0 inclus et 360 exclus.
     *
     * @param deltaAngle variation d'angle en degrés
     */
    public void ajouterboussole(int deltaAngle) {
        boussole = ((boussole + deltaAngle) % 360 + 360) % 360;
    }

    // ==========================================
    // ============== DÉPLACEMENTS ===============
    // ==========================================

    /**
     * Fait avancer le robot d'une distance donnée en centimètres
     * à une vitesse spécifiée. Interrompt toute rotation asynchrone
     * en cours avant le déplacement.
     *
     * @param d distance à parcourir en centimètres
     * @param v vitesse linéaire appliquée au pilote en millimètres par seconde
     */
    public void avancer(double d, int v) {
        if (rotationAsyncEnCours) {
            stop();
        }

        // Le pilote utilise les millimètres : conversion des centimètres.
        pilot.setLinearSpeed(v);
        pilot.travel(d * 10);
    }

    /**
     * Fait avancer le robot en continu à la vitesse indiquée.
     * Interrompt toute rotation asynchrone en cours avant de démarrer
     * l'avance continue.
     *
     * @param speed vitesse linéaire en millimètres par seconde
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
     * Interrompt toute rotation asynchrone en cours avant le recul.
     *
     * @param d distance de recul en centimètres
     */
    public void reculer(double d) {
        if (rotationAsyncEnCours) {
            stop();
        }

        // Le pilote utilise les millimètres : conversion des centimètres.
        pilot.travel(-d * 10);
    }

    // ==========================================
    // ================ ROTATIONS ================
    // ==========================================

    /**
     * Fait pivoter le robot vers la droite d'un angle donné,
     * avec un facteur de correction, et met à jour la boussole.
     *
     * @param angle angle de rotation vers la droite en degrés
     */
    public void tournerD(int angle) {
        stop();
        pilot.setAngularSpeed(100);
        pilot.rotate(0.88 * (double) angle);
        ajouterboussole(angle);
    }

    /**
     * Fait pivoter le robot vers la gauche d'un angle donné,
     * avec un facteur de correction, et met à jour la boussole.
     *
     * @param angle angle de rotation vers la gauche en degrés
     */
    public void tournerG(int angle) {
        stop();
        pilot.setAngularSpeed(90);
        pilot.rotate(-0.88 * (double) angle);
        ajouterboussole(-angle);
    }

    /**
     * Lance une rotation vers la gauche d'un angle donné
     * sans bloquer l'exécution du programme.
     *
     * @param angle angle de rotation vers la gauche en degrés
     */
    public void asyncTournerG(int angle) {
        stop();
        dernierAngleRotation = 0;

        pilot.setAngularSpeed(90);
        pilot.rotate(-COEFFICIENT_ROTATION_ASYNC * angle, true);
        rotationAsyncEnCours = true;
    }

    /**
     * Lance une rotation vers la droite d'un angle donné
     * sans bloquer l'exécution du programme.
     *
     * @param angle angle de rotation vers la droite en degrés
     */
    public void asyncTournerD(int angle) {
        stop();
        dernierAngleRotation = 0;

        pilot.setAngularSpeed(70);
        pilot.rotate(COEFFICIENT_ROTATION_ASYNC * angle, true);
        rotationAsyncEnCours = true;
    }

    /**
     * Arrête le pilote après avoir finalisé le calcul
     * d'une éventuelle rotation asynchrone en cours.
     */
    public void stop() {
        // Lecture avant stop(), qui peut modifier les informations du mouvement.
        terminerRotationAsync();
        pilot.stop();
    }

    /**
     * Indique si le pilote est actuellement en mouvement et met à jour
     * la boussole si une rotation asynchrone vient de s'achever.
     *
     * @return {@code true} si le robot est en mouvement, {@code false} sinon
     */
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
    // ================= PINCE ===================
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
    }

    /**
     * Ouvre la pince et attend la fin du mouvement.
     */
    public void ouvrirPince() {
        ouvrirPinceAsync();
        moteurPince.waitComplete();
    }

    /**
     * Ferme avec palet à {@value #POSITION_SERRAGE_PALET} degrés,
     * ou sans palet à 0 degré, après avoir attendu la fin d'un mouvement.
     *
     * @param avecPalet {@code true} pour fermer à la position de serrage
     *                  du palet, {@code false} pour fermer à la position 0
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
     * Ferme complètement la pince sans palet.
     */
    public void serrerPince() {
        serrerPince(false);
    }

    /**
     * Renvoie la position angulaire du moteur de la pince pour les tests.
     *
     * @return le compteur courant du moteur de la pince en degrés
     */
    public int getPositionPince() {
        return moteurPince.getTachoCount();
    }

    /**
     * Effectue un enchaînement de deux courbes en forme de S,
     * afin de conserver le cap initial à la fin du mouvement.
     *
     * @param versDroite {@code true} pour amorcer la première courbe
     *                   vers la droite, {@code false} vers la gauche
     * @param angle amplitude angulaire de chaque arc en degrés
     * @param rayonMm rayon de courbure en millimètres
     */
    public void courbeS(boolean versDroite, int angle, double rayonMm) {
        if (rotationAsyncEnCours) {
            stop();
        }

        final double CORRECTION = 0.88;
        int sens = versDroite ? 1 : -1;
        pilot.setLinearSpeed(300);

        // Première courbe : le robot s'écarte.
        pilot.arc(sens * rayonMm, CORRECTION * angle);

        // Deuxième courbe : le robot se redresse.
        pilot.arc(-sens * rayonMm, CORRECTION * angle);
    }
}
