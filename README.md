# RobotDeFou — Robot Ramasseur de Palets (LEGO Mindstorms EV3)

Projet collectif a l'issu du cours d'introduction en Intelligence Artificielle donné par le Prof D.PELLIER dans le cadre de LA L3 MIASHS à l'Université Grenoble Alpes.

---

## Stratégie et Fonctionnalités

---

## Architecture du Code (`src/`)

* **`RobotDeFou.java`** : machine à états : (`debut`, `chercherPaletsApresDebut`), algorithmes de traitement du signal ultrason (`scanner`, `detecterTousLesPalets`, `sondeDroiteGauche`) et chronomètre de ma
* **`Action.java`** : partie matérielle pilotant le châssis (`MovePilot`), les rotations synchrones/asynchrones, la mise à jour de la boussole interne et les mouvements de la pince.
* **`Capteur.java`** : initialisation et lecture des capteurs (distances en mètres, couleur au sol, état du bouton poussoir de la pince).

---

* ## Prérequis et Installation

* **Environnement :** Java  + framework **leJOS EV3** (`ev3classes.jar`).
* **IDE :** Eclipse avec le plugin *leJOS EV3*.

* ## Lancement d'un Match


## Matériel et Câblage



---

## Équipe

* **HADDADOU Hadjer**
* **MATHON Candice**
* **SAOU Medi**
* **WEYMEERSCH Ruben**
