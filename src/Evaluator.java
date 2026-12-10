import java.util.*;

/**
 * Évalue les classifieurs : matrice de confusion, taux de reconnaissance,
 * F-mesure et courbes Précision/Rappel.
 */
public class Evaluator {

    /** Les mesures de performance d'une classification. */
    public static class ClassificationMetrics {
        /** Matrice de confusion (lignes : classes réelles, colonnes : prédites). */
        public int[][] confusionMatrix;
        /** Le taux de reconnaissance global, entre 0 et 1. */
        public double accuracy;
        /** La précision de chaque classe. */
        public double[] precisionPerClass;
        /** Le rappel de chaque classe. */
        public double[] recallPerClass;
        /** La F-mesure de chaque classe. */
        public double[] fMeasurePerClass;
        /** La moyenne des F-mesures sur les classes. */
        public double macroFMeasure;
        
        /**
         * Constructeur de ClassificationMetrics.
         */
        public ClassificationMetrics() {
        }
        
        /**
         * Affiche le rapport complet dans la console.
         *
         * @param title Le titre du rapport.
         */
        public void printReport(String title) {
            int numClasses = confusionMatrix.length;
            System.out.println("\n--- " + title + " ---");
            System.out.printf("Taux de reconnaissance global (Accuracy) : %.2f%%%n", accuracy * 100.0);
            System.out.printf("F-mesure moyenne (Macro-F1)              : %.4f%n", macroFMeasure);

            System.out.println("\nMatrice de confusion (Lignes = Reelle, Colonnes = Predite) :");
            System.out.print("     ");
            for (int c = 0; c < numClasses; c++) System.out.printf("S%02d  ", c + 1);
            System.out.println();

            for (int i = 0; i < numClasses; i++) {
                System.out.printf("S%02d |", i + 1);
                for (int j = 0; j < numClasses; j++) {
                    System.out.printf("%3d  ", confusionMatrix[i][j]);
                }
                System.out.printf("| P=%.2f R=%.2f F1=%.2f%n",
                        precisionPerClass[i], recallPerClass[i], fMeasurePerClass[i]);
            }
        }
    }
    
    /**
     * Constructeur de Evaluator.
     */
    public Evaluator() {
    }

    /** Les points d'une courbe Précision/Rappel moyenne et son aire. */
    public static class PRCurveResult {
        /** Le rappel moyen à chaque rang (1 à maxK). */
        public double[] meanRecall;
        /** La précision moyenne à chaque rang (1 à maxK). */
        public double[] meanPrecision;
        /** L'aire sous la courbe (méthode des trapèzes). */
        public double auc;
        
        /**
         * Constructeur de PRCurveResult.
         */
        public PRCurveResult() {
        }

        /**
         * Affiche un résumé : AUC, P@1, P@5 et R@12. Nécessite au moins 12 rangs.
         *
         * @param methodName Le nom de la méthode.
         */
        public void printSummary(String methodName) {
            System.out.printf("Methode %-15s | AUC (K=12) = %.4f | P@1 = %.2f%% | P@5 = %.2f%% | R@12 = %.2f%%%n",
                    methodName, auc, meanPrecision[0] * 100, meanPrecision[4] * 100, meanRecall[11] * 100);
        }
    }

    /**
     * Calcule la matrice de confusion, le taux de reconnaissance, la précision,
     * le rappel et la F-mesure.
     *
     * @param trueLabels Les classes réelles (numérotées à partir de 1).
     * @param predLabels Les classes prédites (numérotées à partir de 1).
     * @param numClasses Le nombre de classes.
     * @return Les mesures calculées.
     */
    public static ClassificationMetrics computeMetrics(int[] trueLabels, int[] predLabels, int numClasses) {
        ClassificationMetrics m = new ClassificationMetrics();
        m.confusionMatrix = new int[numClasses][numClasses];
        m.precisionPerClass = new double[numClasses];
        m.recallPerClass = new double[numClasses];
        m.fMeasurePerClass = new double[numClasses];

        int correct = 0;
        for (int i = 0; i < trueLabels.length; i++) {
            int t = trueLabels[i] - 1; // classes 1..C -> indices 0..C-1
            int p = predLabels[i] - 1;
            m.confusionMatrix[t][p]++;
            if (t == p) correct++;
        }

        m.accuracy = (double) correct / trueLabels.length;
        double sumF1 = 0.0;

        for (int c = 0; c < numClasses; c++) {
            int tp = m.confusionMatrix[c][c];
            int rowSum = 0; // Total réel de la classe c (TP + FN)
            int colSum = 0; // Total prédit pour la classe c (TP + FP)

            for (int k = 0; k < numClasses; k++) {
                rowSum += m.confusionMatrix[c][k];
                colSum += m.confusionMatrix[k][c];
            }

            m.precisionPerClass[c] = (colSum > 0) ? (double) tp / colSum : 0.0;
            m.recallPerClass[c] = (rowSum > 0) ? (double) tp / rowSum : 0.0;

            if (m.precisionPerClass[c] + m.recallPerClass[c] > 0) {
                m.fMeasurePerClass[c] = 2.0 * m.precisionPerClass[c] * m.recallPerClass[c]
                        / (m.precisionPerClass[c] + m.recallPerClass[c]);
            }
            sumF1 += m.fMeasurePerClass[c];
        }

        m.macroFMeasure = sumF1 / numClasses;
        return m;
    }

    /**
     * Évaluation Leave-One-Out (LOOCV) du k-NN (2.a) : chaque échantillon est testé
     * à tour de rôle, tous les autres servant à l'apprentissage.
     *
     * @param dataset Les échantillons d'une méthode.
     * @param numClasses Le nombre de classes.
     * @param k Le nombre de voisins.
     * @param metric La métrique de distance.
     * @return Les mesures de performance.
     */
    public static ClassificationMetrics evaluateKNN_LOOCV(
            List<DataLoader.Sample> dataset, int numClasses, int k, Distance.Metric metric) {
        int n = dataset.size();
        int[] trueLabels = new int[n];
        int[] predLabels = new int[n];

        for (int i = 0; i < n; i++) {
            DataLoader.Sample query = dataset.get(i);
            trueLabels[i] = query.classId;

            List<DataLoader.Sample> trainSet = new ArrayList<>(n - 1);
            for (int j = 0; j < n; j++) {
                if (i != j) trainSet.add(dataset.get(j));
            }
            predLabels[i] = KNNClassifier.predict(query, trainSet, k, metric);
        }
        return computeMetrics(trueLabels, predLabels, numClasses);
    }

    /**
     * Validation croisée stratifiée à numFolds plis pour le k-NN (2.a).
     * Avec 4 plis, chaque classe fournit 9 échantillons d'apprentissage et 3 de test.
     *
     * @param dataset Les échantillons d'une méthode.
     * @param numClasses Le nombre de classes.
     * @param numFolds Le nombre de plis.
     * @param k Le nombre de voisins.
     * @param metric La métrique de distance.
     * @return Les mesures de performance cumulées sur tous les plis.
     */
    public static ClassificationMetrics evaluateKNN_StratifiedKFold(
            List<DataLoader.Sample> dataset, int numClasses, int numFolds, int k, Distance.Metric metric) {
        int n = dataset.size();
        int[] trueLabels = new int[n];
        int[] predLabels = new int[n];

        for (int fold = 0; fold < numFolds; fold++) {
            List<DataLoader.Sample> trainSet = new ArrayList<>();
            List<Integer> testIndices = new ArrayList<>();

            // Chaque classe a 12 échantillons (indices locaux 0..11)
            for (int i = 0; i < n; i++) {
                // Position de l'échantillon dans sa classe (0 à 11), qui détermine son pli
                int sampleIdxInClass = (dataset.get(i).sampleId - 1);
                if (sampleIdxInClass % numFolds == fold) {
                    testIndices.add(i);
                } else {
                    trainSet.add(dataset.get(i));
                }
            }

            for (int idx : testIndices) {
                DataLoader.Sample query = dataset.get(idx);
                trueLabels[idx] = query.classId;
                predLabels[idx] = KNNClassifier.predict(query, trainSet, k, metric);
            }
        }
        return computeMetrics(trueLabels, predLabels, numClasses);
    }

    /**
     * Évaluation Leave-One-Out (LOOCV) du vote majoritaire (2.c).
     *
     * @param allDatasets Les jeux de données de toutes les méthodes.
     * @param numClasses Le nombre de classes.
     * @param k Le nombre de voisins.
     * @param metric La métrique de distance.
     * @return Les mesures de performance.
     */
    public static ClassificationMetrics evaluateMajorityVote_LOOCV(
            Map<String, List<DataLoader.Sample>> allDatasets, int numClasses, int k, Distance.Metric metric) {
        List<DataLoader.Sample> ref = allDatasets.values().iterator().next();
        int n = ref.size();
        int[] trueLabels = new int[n];
        int[] predLabels = new int[n];

        for (int i = 0; i < n; i++) {
            trueLabels[i] = ref.get(i).classId;
            List<Integer> trainIndices = new ArrayList<>(n - 1);
            for (int j = 0; j < n; j++) {
                if (i != j) trainIndices.add(j);
            }
            predLabels[i] = MajorityVoteClassifier.predict(i, trainIndices, allDatasets, k, metric);
        }
        return computeMetrics(trueLabels, predLabels, numClasses);
    }

    /**
     * Évaluation de k-means (2.b) avec les critères de l'étape 3.b.
     * <p>
     * k-means est non supervisé : ses clusters ne portent pas de nom de classe.
     * Après le clustering, chaque cluster est associé à sa classe majoritaire
     * (en cas d'égalité, la classe de plus petit numéro). Les vraies classes ne
     * servent qu'à cette évaluation, pas à la construction des clusters.
     * Plusieurs clusters peuvent être associés à la même classe ; une classe sans
     * cluster a alors une F-mesure nulle.
     *
     * @param dataset Les échantillons d'une méthode.
     * @param numClasses Le nombre de classes, utilisé aussi comme nombre de clusters.
     * @param maxIterations Le nombre maximal d'itérations de k-means.
     * @param seed La graine aléatoire de l'initialisation.
     * @return Les mesures de performance.
     */
    public static ClassificationMetrics evaluateKMeans(
            List<DataLoader.Sample> dataset, int numClasses, int maxIterations, long seed) {
        KMeansClusterer.ClusteringResult res = KMeansClusterer.fit(dataset, numClasses, maxIterations, seed);
        int n = dataset.size();

        // Effectif de chaque classe dans chaque cluster
        int[][] counts = new int[numClasses][numClasses];
        for (int i = 0; i < n; i++) {
            counts[res.assignments[i]][dataset.get(i).classId - 1]++;
        }

        // Classe majoritaire de chaque cluster (numérotée à partir de 1)
        int[] clusterLabel = new int[numClasses];
        for (int c = 0; c < numClasses; c++) {
            int best = 0;
            for (int cls = 1; cls < numClasses; cls++) {
                if (counts[c][cls] > counts[c][best]) best = cls;
            }
            clusterLabel[c] = best + 1;
        }

        int[] trueLabels = new int[n];
        int[] predLabels = new int[n];
        for (int i = 0; i < n; i++) {
            trueLabels[i] = dataset.get(i).classId;
            predLabels[i] = clusterLabel[res.assignments[i]];
        }
        return computeMetrics(trueLabels, predLabels, numClasses);
    }

    /**
     * Étape 3.c : courbe Précision/Rappel moyenne et AUC du k-NN, en Leave-One-Out.
     * Il reste 11 échantillons de la classe de la requête dans la base.
     *
     * @param dataset Les échantillons d'une méthode.
     * @param maxK Le nombre de rangs étudiés (12 ici).
     * @param metric La métrique de distance.
     * @return La courbe moyenne et son aire.
     */
    public static PRCurveResult computePRCurveKNN(
            List<DataLoader.Sample> dataset, int maxK, Distance.Metric metric) {
        int n = dataset.size();
        int totalRelevant = 11; // 12 échantillons par classe moins la requête elle-même
        double[] sumPrec = new double[maxK];
        double[] sumRec = new double[maxK];

        for (int i = 0; i < n; i++) {
            DataLoader.Sample query = dataset.get(i);
            List<DataLoader.Sample> trainSet = new ArrayList<>(n - 1);
            for (int j = 0; j < n; j++) {
                if (i != j) trainSet.add(dataset.get(j));
            }

            List<KNNClassifier.Neighbor> neighbors = KNNClassifier.getSortedNeighbors(query, trainSet, metric);
            int relevantFound = 0;
            for (int r = 0; r < maxK; r++) {
                if (neighbors.get(r).sample.classId == query.classId) {
                    relevantFound++;
                }
                sumPrec[r] += (double) relevantFound / (r + 1);
                sumRec[r] += (double) relevantFound / totalRelevant;
            }
        }

        return finalizePRCurve(sumPrec, sumRec, n, maxK);
    }

    /**
     * Étape 3.c : courbe Précision/Rappel et AUC du vote majoritaire (2.c).
     * <p>
     * Pour obtenir un classement, le vote porte sur les échantillons retrouvés :
     * chaque méthode vote pour ses maxK plus proches voisins. Les candidats sont
     * triés par nombre de votes décroissant, puis, à égalité, par rang moyen
     * croissant chez les méthodes qui ont voté pour eux, puis par indice.
     * Suppose 12 échantillons par classe, rangés par classe puis par numéro.
     *
     * @param allDatasets Les jeux de données de toutes les méthodes.
     * @param maxK Le nombre de rangs étudiés (12 ici).
     * @param metric La métrique de distance.
     * @return La courbe moyenne et son aire.
     */
    public static PRCurveResult computePRCurveMajorityVote(
            Map<String, List<DataLoader.Sample>> allDatasets, int maxK, Distance.Metric metric) {
        List<DataLoader.Sample> ref = allDatasets.values().iterator().next();
        int n = ref.size();
        int totalRelevant = 11;
        double[] sumPrec = new double[maxK];
        double[] sumRec = new double[maxK];

        for (int i = 0; i < n; i++) {
            int queryClass = ref.get(i).classId;
            int[] votes = new int[n];    // Nombre de méthodes ayant voté pour chaque candidat
            int[] rankSum = new int[n];  // Somme des rangs chez ces méthodes (départage)

            for (List<DataLoader.Sample> dataset : allDatasets.values()) {
                DataLoader.Sample query = dataset.get(i);
                List<DataLoader.Sample> trainSet = new ArrayList<>(n - 1);
                for (int j = 0; j < n; j++) {
                    if (i != j) trainSet.add(dataset.get(j));
                }
                List<KNNClassifier.Neighbor> neighbors = KNNClassifier.getSortedNeighbors(query, trainSet, metric);
                for (int rank = 0; rank < maxK; rank++) {
                    DataLoader.Sample cand = neighbors.get(rank).sample;
                    // Retrouve l'indice du candidat dans la liste d'origine
                    int origIdx = (cand.classId - 1) * 12 + (cand.sampleId - 1);
                    votes[origIdx]++;
                    rankSum[origIdx] += rank;
                }
            }

            // Seuls les candidats ayant reçu au moins un vote sont classés (au moins maxK)
            List<Integer> sortedCandidates = new ArrayList<>();
            for (int j = 0; j < n; j++) {
                if (votes[j] > 0) sortedCandidates.add(j);
            }
            sortedCandidates.sort((a, b) -> {
                if (votes[a] != votes[b]) return Integer.compare(votes[b], votes[a]);
                int byRank = Double.compare((double) rankSum[a] / votes[a], (double) rankSum[b] / votes[b]);
                return (byRank != 0) ? byRank : Integer.compare(a, b);
            });

            int relevantFound = 0;
            for (int r = 0; r < maxK; r++) {
                int candIdx = sortedCandidates.get(r);
                if (ref.get(candIdx).classId == queryClass) {
                    relevantFound++;
                }
                sumPrec[r] += (double) relevantFound / (r + 1);
                sumRec[r] += (double) relevantFound / totalRelevant;
            }
        }

        return finalizePRCurve(sumPrec, sumRec, n, maxK);
    }

    /**
     * Moyenne les précisions et les rappels sur les requêtes puis calcule l'AUC.
     *
     * @param sumPrec La somme des précisions à chaque rang.
     * @param sumRec La somme des rappels à chaque rang.
     * @param n Le nombre de requêtes.
     * @param maxK Le nombre de rangs.
     * @return La courbe moyenne et son aire.
     */
    private static PRCurveResult finalizePRCurve(double[] sumPrec, double[] sumRec, int n, int maxK) {
        PRCurveResult res = new PRCurveResult();
        res.meanPrecision = new double[maxK];
        res.meanRecall = new double[maxK];

        for (int r = 0; r < maxK; r++) {
            res.meanPrecision[r] = sumPrec[r] / n;
            res.meanRecall[r] = sumRec[r] / n;
        }

        // AUC : rectangle initial (de R=0 au premier rappel, précision P[0]),
        // puis règle des trapèzes entre les rangs suivants
        double auc = res.meanRecall[0] * res.meanPrecision[0];
        for (int r = 1; r < maxK; r++) {
            double deltaR = res.meanRecall[r] - res.meanRecall[r - 1];
            double avgP = 0.5 * (res.meanPrecision[r] + res.meanPrecision[r - 1]);
            auc += deltaR * avgP;
        }
        res.auc = auc;
        return res;
    }
}