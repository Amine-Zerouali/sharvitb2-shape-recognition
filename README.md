# Classification & Reconnaissance de Formes

[![Java Version](https://img.shields.io/badge/Java-8%2B-blue)](https://www.oracle.com/java/)
[![Swing](https://img.shields.io/badge/UI-Swing-orange)](https://docs.oracle.com/javase/tutorial/uiswing/)
[![Dataset](https://img.shields.io/badge/Dataset-Sharvit%20B2-lightgrey)](#base-de-données)
[![Sans dépendance](https://img.shields.io/badge/Dépendances-aucune-green)](#prérequis)
[![Université Paris Cité](https://img.shields.io/badge/Université-Paris%20Cité-red)](https://u-paris.fr/)

---

## Description

Ce projet propose une application Java/Swing de **reconnaissance de formes** sur la base d'images binaires **Sharvit B2** (18 classes × 12 formes). Chaque forme est décrite par cinq **descripteurs** (vecteurs de caractéristiques pré-calculés), et l'objectif est d'attribuer à chaque forme sa classe le plus fiablement possible.

Trois approches sont implémentées en Java et comparées, puis complétées par un **SVM** (étape 2.d, optionnelle, en Python) :

- **k plus proches voisins (k-NN)** : classification supervisée, un classifieur par descripteur ;
- **k-means** : classification non supervisée (clustering) ;
- **Vote majoritaire** : fusion des décisions des 5 classifieurs k-NN.
- **SVM à noyau RBF** (étape 2.d, Python / scikit-learn) : classifieur discriminant de référence, un SVM par descripteur.

L'évaluation repose sur la matrice de confusion, le taux de reconnaissance, la F-mesure, les courbes Précision/Rappel (avec AUC), plusieurs protocoles de validation croisée et une étude de passage à l'échelle (6 → 12 → 18 classes). Tout est pilotable depuis une interface graphique.

---

## Auteurs

- **Takenne Mekem Simeon**
- **Zerouali Amine**

*Projet réalisé dans le cadre du cours IRF (Master 1) à Université Paris Cité (Décembre 2026)*

---

## Prérequis

- **Java JDK 8** ou supérieur (testé avec OpenJDK 21)
- Aucune bibliothèque externe : uniquement la bibliothèque standard Java (Swing, AWT, `javax.imageio`)
- *(Étape 2.d uniquement)* **Python 3** avec `numpy` et `scikit-learn` : `pip install numpy scikit-learn`

---

## Structure du projet

```
IRF projet/
│
├── src/                          # Code source Java (package par défaut)
│   ├── MainGUI.java              # Point d'entrée : interface graphique Swing
│   ├── DataLoader.java           # Lecture des fichiers de signatures
│   ├── Distance.java             # Distances L1 (Manhattan) et L2 (euclidienne)
│   ├── KNNClassifier.java        # Classifieur k-NN
│   ├── KMeansClusterer.java      # Clustering k-means
│   ├── MajorityVoteClassifier.java # Fusion des 5 k-NN par vote majoritaire
│   ├── Evaluator.java            # Métriques, validation croisée, courbes P/R
│   ├── ExperimentRunner.java     # Étude paramétrique et passage à l'échelle
│   └── CurvePlotter.java         # Tracé des courbes (CSV → PNG)
│
├── pr_curves_6classes.csv/.png   # Résultats exportés (étape 3.c)
├── scaling_6_12_18.csv/.png      # Résultats exportés (étape 4.b)
├── step2d_svm.py                 # Étape 2.d : SVM RBF (script Python autonome)
├── step2d_svm_results.csv        # Résultats exportés (étape 2.d)
│
├── =Signatures/                  # Descripteurs utilisés par l'application
│   ├── =ART/                     # *.art
│   ├── =GFD/                     # *.gfd
│   ├── =Zernike7/                # *.zrk
│   ├── =Yang/                    # *.yng
│   └── =SA/                      # *.sa
│
└── =SharvitB2/                   # Base d'origine
    └── =SharvitB2/
        ├── =Corpus/pgm/          # 216 images binaires (.pgm)
        └── =Signatures/          # Copie des descripteurs
```

---

## Base de données

La base **Sharvit B2** contient **216 silhouettes binaires** réparties en **18 classes de 12 formes**. Les fichiers sont nommés `sXXnYYY` :

| Partie | Signification | Valeurs |
|--------|---------------|---------|
| `sXX` | Numéro de la classe | `01` à `18` |
| `nYYY` | Numéro de la forme dans la classe | `001` à `012` |

Pour chaque image, cinq descripteurs sont fournis :

| Descripteur | Extension | Dossier | Dimension |
|-------------|-----------|---------|-----------|
| **ART** : Angular Radial Transform | `.art` | `=ART` | 36 |
| **GFD** : Generic Fourier Descriptor | `.gfd` | `=GFD` | 100 |
| **ZRK** : Moments de Zernike (ordre 7) | `.zrk` | `=Zernike7` | 18 |
| **YNG** : Descripteur de Yang | `.yng` | `=Yang` | 29 |
| **SA** : Descripteur SA | `.sa` | `=SA` | 20 |

### Format des fichiers de signatures

Un fichier texte par forme, contenant **une valeur réelle par ligne** (les lignes vides sont ignorées) :

```
0.00809775
0.33886
0.16632
0.168579
...
```

---

## Modélisation Mathématique

### Distances

Pour deux vecteurs de caractéristiques **a** et **b** de dimension `n` :

| Distance | Formule |
|----------|---------|
| **L1** (Manhattan) | `d₁(a, b) = Σ \|aᵢ − bᵢ\|` |
| **L2** (euclidienne) | `d₂(a, b) = √( Σ (aᵢ − bᵢ)² )` |

### Critères d'évaluation

| Symbole | Définition |
|---------|-----------|
| `TP_c` | Formes de la classe `c` correctement prédites |
| `FP_c` | Formes prédites `c` à tort |
| `FN_c` | Formes de la classe `c` prédites dans une autre classe |
| **Taux de reconnaissance** | `Σ TP_c / N` |
| **Précision** | `P_c = TP_c / (TP_c + FP_c)` |
| **Rappel** | `R_c = TP_c / (TP_c + FN_c)` |
| **F-mesure** | `F_c = 2 × P_c × R_c / (P_c + R_c)` |
| **Macro-F1** | Moyenne des `F_c` sur toutes les classes |

---

## Algorithmes de Classification

### 1. k plus proches voisins (k-NN)

**Principe :** Classification supervisée. Une forme inconnue reçoit la classe majoritaire parmi ses `k` plus proches voisins de la base d'apprentissage.

**Fonctionnement détaillé :**

> **Calcul des distances :** Distance (L1 ou L2) entre la forme requête et chaque forme d'apprentissage

> **Tri :** Les voisins sont triés du plus proche au plus lointain

> **Vote :**
> - Chacun des `k` premiers voisins vote pour sa classe
> - La classe ayant le plus de votes l'emporte
> - **En cas d'égalité :** la classe possédant le voisin le plus proche est retenue

**Stratégie :** Un classifieur indépendant par descripteur (ART, GFD, ZRK, YNG, SA)

| Avantages | Limites |
|---|---|
| Simple, aucun apprentissage, très performant ici | Coût de calcul proportionnel à la taille de la base |
| Fournit un classement des voisins (courbes P/R) | Sensible à l'échelle des descripteurs |

---

### 2. k-means (Classification non supervisée)

**Principe :** Partitionne les formes en `K` groupes (clusters) homogènes sans utiliser les étiquettes de classe.

**Fonctionnement détaillé :**

> **Initialisation :** `K` centroïdes choisis aléatoirement parmi `K` formes distinctes (graine fixée pour la reproductibilité)

> **Boucle (au plus 100 itérations) :**
> - **Affectation :** chaque forme est rattachée au centroïde le plus proche (distance L2)
> - **Mise à jour :** chaque centroïde devient le barycentre de son cluster
> - Un cluster vide est réinitialisé sur une forme aléatoire
> - **Arrêt :** dès que plus aucune affectation ne change

> **Évaluation :** chaque cluster est associé à sa **classe majoritaire** (à égalité, la classe de plus petit numéro), ce qui permet de calculer pureté, matrice de confusion et F-mesure. Les vraies classes ne servent qu'à cette évaluation.

**Sortie :** affectations, centroïdes, **SSE** (somme des erreurs quadratiques) et nombre d'itérations

| Avantages | Limites |
|---|---|
| N'a pas besoin d'étiquettes | Dépend fortement de l'initialisation |
| Révèle la structure naturelle des données | Plusieurs clusters peuvent capter la même classe |

---

### 3. Vote Majoritaire (Fusion de classifieurs)

**Principe :** Combine les décisions des 5 classifieurs k-NN (un par descripteur) afin de compenser les faiblesses de chacun.

**Fonctionnement détaillé :**

> **Prédictions individuelles :** Chaque descripteur produit une prédiction k-NN

> **Vote :** Chaque méthode donne une voix à la classe qu'elle a prédite

> **Départage des égalités :**
> - Pour chaque méthode, distance au plus proche voisin **divisée par la dimension du vecteur** (normalisation entre descripteurs de tailles différentes)
> - La classe associée à la plus petite distance normalisée l'emporte

> **Variante pour les courbes Précision/Rappel :** chaque méthode vote pour ses `K = 12` plus proches voisins ; les formes candidates sont classées par nombre de votes décroissant, puis par rang moyen croissant.

| Avantages | Limites |
|---|---|
| Plus robuste que chaque descripteur isolé | 5 fois plus coûteux qu'un k-NN seul |
| Meilleure résistance au passage à l'échelle | Un descripteur faible (SA) pèse autant que les autres |

---

### 4. SVM à noyau RBF (étape 2.d, Python)

**Principe :** Classifieur supervisé discriminant : il cherche l'hyperplan à marge maximale dans l'espace induit par le noyau gaussien `K(x, x') = exp(−γ‖x − x'‖²)`. Il sert ici de point de comparaison avec le k-NN.

**Fonctionnement détaillé :**

> **Pipeline (un par descripteur) :** `StandardScaler` (z-score) puis `SVC(kernel="rbf", C=10, gamma="scale")`

> **Pas de fuite de données :** le `StandardScaler` est ajusté uniquement sur l'ensemble d'apprentissage de chaque pli

> **Multi-classes :** schéma un-contre-un (comportement par défaut de `SVC`)

> **Hyperparamètres fixes :** `C` et `γ` ne sont pas optimisés (pas de recherche par grille)

| Avantages | Limites |
|---|---|
| Frontières non linéaires, bon comportement en grande dimension | Sensible à `C`, `γ` et à la standardisation |
| Souvent plus robuste que le k-NN quand le nombre de classes augmente | Moins interprétable, pas de classement des voisins (donc pas de courbes P/R) |

---

### Comparaison des approches

| Approche | Type | Qualité | Paramètres |
|----------|------|---------|------------|
| k-NN | Supervisé | Très haute (sauf SA) | `k`, distance |
| k-means | Non supervisé | Moyenne | `K`, graine, itérations max |
| Vote majoritaire | Supervisé (fusion) | Très haute et stable | `k`, distance |
| SVM (RBF) | Supervisé | Très haute sur 6 classes, plus nuancée à 18 | `C`, `γ`, standardisation |


---

## Protocoles d'Évaluation

| Protocole | Découpage par classe | Description |
|-----------|---------------------|-------------|
| **Leave-One-Out (LOOCV)** | 11 apprentissage / 1 test | Chaque forme est testée tour à tour contre toutes les autres |
| **Stratified 4-Fold** | 9 apprentissage / 3 test | 4 plis équilibrés par classe |
| **Stratified 3-Fold** | 8 apprentissage / 4 test | 3 plis équilibrés par classe |

**SVM (étape 2.d) :** évalué en LOOCV et en Stratified 4-Fold (plis fixes : la forme `n` va dans le pli `(n−1) mod 4`, soit 3 formes de test par classe). Le 3-Fold n'est pas calculé pour le SVM.

**Courbes Précision/Rappel (K = 12) :** en LOOCV, pour chaque requête on parcourt les 12 premiers voisins ; 11 formes pertinentes restent dans la base. Les courbes sont moyennées sur toutes les requêtes et l'**AUC** est calculée par la méthode des trapèzes.

---

## Étapes du projet

| Étape | Contenu |
|-------|---------|
| **1** | Chargement des données : nombre d'échantillons et dimension de chaque descripteur |
| **2** | Tests unitaires sur `s01n001` : k-NN (2.a, L1 et L2), k-means sur ART (2.b), vote majoritaire (2.c) |
| **2.d** | *(optionnelle)* SVM RBF en Python : LOOCV et 4-Fold sur 6 classes, puis passage à l'échelle 6 / 12 / 18 classes (`step2d_svm.py`) |
| **3** | Évaluation supervisée (3.a, 3.b) : matrices de confusion, F-mesures, k-means ; courbes P/R et AUC (3.c) |
| **4.a** | Étude paramétrique sur 6 classes : `k ∈ {1, 3, 5, 7}`, L1 vs L2, protocoles de découpage, k-means sur 20 initialisations |
| **4.b** | Passage à l'échelle : k-NN et vote majoritaire sur 6, 12 et 18 classes |

---

## Paramétrage

| Paramètre | Description | Valeur par défaut |
|-----------|-------------|-------------------|
| **k** | Nombre de voisins du k-NN (réglable de 1 à 20 dans le test interactif) | `3` |
| **Distance** | Métrique utilisée par le k-NN | `L2` |
| **Nombre de classes** | Classes utilisées pour les étapes 1 à 4.a et le test interactif | `6` |
| **K (k-means)** | Nombre de clusters (= nombre de classes) | `6` |
| **Itérations max (k-means)** | Limite de l'algorithme | `100` |
| **Graine (k-means)** | Graine aléatoire (étape 3) | `42` |
| **K (courbes P/R)** | Nombre de rangs étudiés | `12` |
| **C (SVM)** | Paramètre de régularisation | `10` |
| **γ (SVM)** | Largeur du noyau RBF | `scale` (= 1 / (d · Var(X))) |
| **Standardisation (SVM)** | z-score, ajusté sur l'apprentissage seulement | activée |

---

## Lancement

**Classe principale :** `MainGUI`

Depuis la racine du projet (là où se trouve le dossier `=Signatures`) :

```bash
# Compilation
javac -encoding UTF-8 -d bin src/*.java

# Exécution
java -cp bin MainGUI
```

Sous Windows (PowerShell / cmd) :

```bat
javac -encoding UTF-8 -d bin src\*.java
java -cp bin MainGUI
```

**Étape 2.d (SVM, Python)**, depuis la racine du projet :

```bash
pip install numpy scikit-learn
python step2d_svm.py --root "=Signatures" --csv step2d_svm_results.csv
```

> Au démarrage, l'application charge automatiquement le dossier `=Signatures` s'il est présent dans le répertoire courant. Sinon, choisissez le dossier racine via **« Parcourir… »** ou **glissez-déposez-le** sur la fenêtre.

---

## Interface graphique

| Zone | Contenu |
|------|---------|
| **Haut : Source des données** | Choix du dossier racine (champ texte, bouton « Parcourir… », glisser-déposer) et rechargement |
| **Haut : Test interactif** | Choix d'un échantillon (`s01n001` … `s06n012`), d'une méthode, de `k` et de la distance, puis bouton **« Tester cet échantillon »** |
| **Gauche : Étapes du projet** | Un bouton par étape (1, 2, 3, 4.a, 4.b), **« Tout exécuter »** et **« Afficher les courbes CSV existantes »** |
| **Centre : Onglets** | *Console & rapports*, *Voisins du test*, *Courbes Précision/Rappel*, *Passage à l'échelle* |
| **Bas** | Barre de statut et barre de progression |

**Onglet « Voisins du test » :** affiche les 15 plus proches voisins de l'échantillon testé (en leave-one-out), avec leur distance. Les lignes sont colorées en **vert** si le voisin appartient à la bonne classe, en **rouge** sinon, et les `k` voisins qui participent réellement au vote sont signalés.

> Les calculs s'exécutent en tâche de fond (`SwingWorker`) : l'interface ne se fige jamais, et les boutons sont désactivés pendant un calcul pour éviter deux traitements simultanés.

---

## Résultats

### Évaluation sur 6 classes (LOOCV, k = 3, L2)

| Méthode | Taux de reconnaissance | Macro-F1 | AUC P/R | P@1 | R@12 |
|---------|-----------------------|----------|---------|-----|------|
| k-NN ART | 98,61 % | 0,9861 | 0,9254 | 100,00 % | 94,70 % |
| k-NN GFD | 98,61 % | 0,9861 | 0,9184 | 100,00 % | 94,32 % |
| k-NN ZRK | **100,00 %** | **1,0000** | 0,8940 | 100,00 % | 92,30 % |
| k-NN YNG | 97,22 % | 0,9720 | 0,7736 | 95,83 % | 84,09 % |
| k-NN SA | 79,17 % | 0,7863 | 0,4963 | 83,33 % | 65,78 % |
| **Vote majoritaire** | **100,00 %** | **1,0000** | **0,9405** | 100,00 % | **95,83 %** |

### k-means (K = 6, moyenne sur 20 initialisations)

| Descripteur | Pureté moyenne | Macro-F1 moyenne |
|-------------|----------------|------------------|
| ART | 85,97 % | 0,8174 |
| GFD | 85,21 % | 0,8112 |
| ZRK | **87,43 %** | **0,8397** |
| YNG | 82,57 % | 0,7845 |
| SA | 66,67 % | 0,5882 |

### Passage à l'échelle (LOOCV, k = 3, L2)

| Approche | 6 classes | 12 classes | 18 classes |
|----------|-----------|------------|------------|
| k-NN ART | 98,61 % | 94,44 % | 90,74 % |
| k-NN GFD | 98,61 % | 95,83 % | **97,22 %** |
| k-NN ZRK | 100,00 % | 97,22 % | 90,28 % |
| k-NN YNG | 97,22 % | 89,58 % | 82,41 % |
| k-NN SA | 79,17 % | 74,31 % | 63,89 % |
| **Vote majoritaire** | **100,00 %** | **97,22 %** | **97,22 %** |

<table>
  <tr>
    <td><img src="pr_curves_6classes.png" alt="Mode 4-voisins" width="500"/></td>
    <td><img src="scaling_6_12_18.png" alt="Mode 8-voisins" width="500"/></td>
  </tr>
  <tr>
    <td align="center"><b>Courbes Précision/Rappel (6 classes, K=12)</b></td>
    <td align="center"><b>Taux de reconnaissance selon le nombre de classes</b></td>
  </tr>
</table>



**Observations :**

- Le **vote majoritaire** obtient les meilleurs résultats et reste le plus stable lorsque le nombre de classes augmente.
- **GFD** est le descripteur le plus robuste au passage à l'échelle ; **ZRK** est parfait sur 6 classes mais chute à 18.
- **SA** est nettement le descripteur le moins discriminant, quelle que soit l'approche.
- L'approche non supervisée (**k-means**) reste en retrait par rapport au k-NN, ce qui est attendu en l'absence d'étiquettes.
- Le **SVM** (voir ci-dessous) améliore plusieurs descripteurs mais ne dépasse pas le vote majoritaire à 18 classes.

### SVM RBF (étape 2.d)

**6 classes** (`C = 10`, `γ = scale`, standardisation) :

| Descripteur | LOOCV Acc | LOOCV F1 | 4-Fold Acc | 4-Fold F1 |
|-------------|-----------|----------|------------|-----------|
| ART | **100,00 %** | **1,0000** | **100,00 %** | **1,0000** |
| GFD | **100,00 %** | **1,0000** | **100,00 %** | **1,0000** |
| ZRK | 98,61 % | 0,9861 | 98,61 % | 0,9861 |
| YNG | **100,00 %** | **1,0000** | **100,00 %** | **1,0000** |
| SA | 77,78 % | 0,7774 | 73,61 % | 0,7381 |

Meilleure méthode (LOOCV, 6 classes) : **ART**, matrice de confusion strictement diagonale (12 par classe).

**Passage à l'échelle** (LOOCV) :

| Approche | 6 classes | 12 classes | 18 classes | Évolution 6 → 18 |
|----------|-----------|------------|------------|------------------|
| SVM ART | **100,00 %** | 96,53 % | **94,44 %** | −5,56 pts |
| SVM GFD | **100,00 %** | 91,67 % | 92,59 % | −7,41 pts |
| SVM ZRK | 98,61 % | **97,92 %** | 92,13 % | −6,48 pts |
| SVM YNG | **100,00 %** | 95,83 % | 90,28 % | −9,72 pts |
| SVM SA | 77,78 % | 73,61 % | 61,57 % | −16,20 pts |

**Comparaison SVM vs k-NN (k = 3, L2), à 18 classes :**

| Descripteur | k-NN | SVM | Écart |
|-------------|------|-----|-------|
| ART | 90,74 % | 94,44 % | +3,70 |
| GFD | **97,22 %** | 92,59 % | −4,63 |
| ZRK | 90,28 % | 92,13 % | +1,85 |
| YNG | 82,41 % | 90,28 % | +7,87 |
| SA | 63,89 % | 61,57 % | −2,32 |

**Observations :**

- Sur 6 classes, le SVM atteint 100 % pour ART, GFD et YNG (contre 98,61 %, 98,61 % et 97,22 % en k-NN) ; ZRK perd une forme (98,61 %).
- À 18 classes, le SVM progresse nettement sur **YNG** (+7,87 pts), **ART** et **ZRK**, mais recule sur **GFD** (−4,63 pts) et **SA**. Le meilleur SVM (ART, 94,44 %) reste sous le **vote majoritaire k-NN** et sous **GFD en k-NN** (97,22 %).
- **SA** reste le descripteur le plus faible avec le SVM (61,57 % à 18 classes) : la limite vient de la représentation, pas du classifieur.
- **Comparaison non strictement équitable** : le SVM utilise une standardisation z-score, pas le k-NN Java, et ses hyperparamètres ne sont pas optimisés. Une partie du gain (surtout sur YNG) peut venir de la normalisation plutôt que du classifieur. Pour isoler l'effet, il faudrait ajouter le z-score au k-NN. La baisse de GFD (100 dimensions pour 216 formes) est probablement liée à la standardisation, qui amplifie des coefficients peu variables, mais ce n'est qu'une hypothèse non testée.

---

## Fichiers exportés

Les étapes 3 et 4.b génèrent dans le **répertoire courant** :

| Fichier | Étape | Contenu |
|---------|-------|---------|
| `pr_curves_6classes.csv` | 3.c | Rappel et précision moyens par rang (1 à 12) pour chaque méthode et le vote |
| `pr_curves_6classes.png` | 3.c | Graphique des courbes Précision/Rappel |
| `scaling_6_12_18.csv` | 4.b | Taux de reconnaissance sur 6, 12 et 18 classes |
| `scaling_6_12_18.png` | 4.b | Graphique du passage à l'échelle |
| `step2d_svm_results.csv` | 2.d | Taux de reconnaissance du SVM sur 6, 12 et 18 classes (généré par `step2d_svm.py`) |

Les CSV utilisent le **point-virgule** comme séparateur (ouverture directe dans Excel). Le bouton **« Afficher les courbes CSV existantes »** permet de retracer les graphiques sans relancer les calculs.

---

*Projet académique — tous droits réservés.*
