# RobotDeFou — Robot Ramasseur de Palets (LEGO Mindstorms EV3)

Projet collectif a l'issu du cours d'introduction à Intelligence Artificielle donné par le Prof D.PELLIER dans le cadre de la L3 MIASHS à l'Université Grenoble Alpes.

---

## Stratégie et Fonctionnalités
* **Séquence initiale (`automatePremiersPalets`) :** enchaînement d'actions calibrées (avancées, rotation, ouverture/fermeture de la pince, reculs) pour prendre et déposer les premiers palets en qualification, suivi de la récupération des palets restants (`recupererPaletsRestants`).
* **Départ et premier palet (`debut`) :** prise d'un premier palet au démarrage, enchaînement d'une courbe (`courbeS`) et d'une avancée calibrée pour rejoindre la zone de dépôt, ouverture/fermeture de la pince, orientation face au terrain (`faceAuTerrain`) et lancement d'une première analyse (`analyser(true)`).
*  **Balayage et filtrage (`scanner`, `detecterTousLesPalets`, `trouverPaletPlusProche`) :** rotation de 360° avec relevé des distances ultrasons, filtrage des cibles (distance entre 15 cm et 95 cm, largeur de 4 à 10 mesures et creux visible autour), choix du palet le plus proche et exclusion de la zone arrière après un dépôt.
*  **Centrage et saisie (`centrerEtAvancer`, `sondeDroiteGauche`, `avancerEtPrendrePalet`) :** alignement sur le palet, avancée par petits pas avec balayages droite-gauche, ouverture de la pince, avancée jusqu'au contact (`S3`) et serrage.
*  **Retour, dépôt et reprise (`revenirAxe`, `deposerPalet`) :** recalage de l'orientation, avancée jusqu'à la ligne blanche au sol, ouverture de la pince pourdeposer palet, petit recul et fermeture de la pince, avec rotation ou repositionnement après trois échecs consécutifs.

---

## Architecture du Code (`src/`)

* **`RobotDeFou.java`** : machine à états : (`debut`, `chercherPaletsApresDebut`), algorithmes de traitement du signal ultrason (`scanner`, `detecterTousLesPalets`, `sondeDroiteGauche`) et chronomètre de la partie en cour pour s'arrêter a 2minutes 30 secondes. 
* **`Action.java`** : partie matérielle pilotant le châssis (`MovePilot`), les rotations synchrones/asynchrones, la mise à jour de la boussole interne et les mouvements de la pince.
* **`Capteur.java`** : initialisation et lecture des capteurs (distances en mètres, couleur au sol, état du bouton poussoir de la pince).
  
Les classes de test ci-dessous servent à vérifier certaines fonctionnalités séparément. Elles ne sont pas nécessaires à l’exécution du programme principal du robot.

* **`TestAction.java`** : teste séparément différentes méthodes de Action, les déplacements, les rotations, l’arrêt et l’ouverture de la pince. Elle ne couvre pas toutes les fonctionnalités.
* **`TestCapteur.java`** : teste séparément différentes méthodes de Capteur, qui vérifie les réponses fournies des capteurs.
* **`TestRobotDeFou.java`** : teste séparément différentes méthodes de RobotDeFou, comme la détection et la récupération de palets. Cette classe reste incomplète et nécessite des corrections pour être exécutée.
  

---

* ## Prérequis et Installation

* **Environnement :** Java  + framework **leJOS EV3** (`ev3classes.jar`).
* **IDE :** Eclipse avec le plugin *leJOS EV3*.

* ## Lancement d'un Match
- **Préparation sur l'arène** : placer les deux roues du robot sur la ligne blanche de la position de départ, orienté face à l'en-but adverse (cap `0°`), avec  **pince fermée et vide** .
- **Exécution du programme** :Après avoir récupéré les codes des trois classes et les avoir mis dans le logiciel Eclipse, connecter le robot et l’appareil contenant le code au même Wi-Fi. Lancer le code de (`RobotDeFou.java`) en appuyant sur « Run » avec la configuration leJOS EV3. Puis attendre que le robot affiche « ENTER pour commencer. » ou « === DEPART MATCH === », en fonction du main utilisé. Appuyer sur ENTER pour les qualifications, ou sur GAUCHE, ENTER ou DROITE pour choisir le départ en compétition.

## Matériel et Câblage

 **Brique programmable :** LEGO Mindstroms EV3.
 * **Moteurs (`Action.java`) :**
   * **Port A :** moteur de la pince (`EV3LargeRegulatedMotor`).
   * **Port B :** moteur roue droite (roues de 56mm).
   * **Port C :** moteur roue gauche (roues de 56mm).
 * **Capteurs (`Capteur.java`) :**
   * **Port S2 :** capteur de couleur (`EV3ColorSensor`, éclairage blanc    activé, mode RGB moyenné).
   * **Port S3 :** capteur de pression (`EV3TouchSensor`).
   * **Port S4 :** capteur à ultrasons (`EV3UltrasonicSensor`, mesure de distance).



---

## Équipe

* **HADDADOU Hadjer**
* **MATHON Candice**
* **SAOU Medi**
* **WEYMEERSCH Ruben**
