import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Lance les expériences de l'étape 4 et exporte au format CSV les résultats
 * des courbes Précision/Rappel (étape 3.c) ainsi que ceux du passage à
 * l'échelle (étape 4.b).
 */
public class ExperimentRunner {
	/**
	 * Constructeur de ExperimentRunner.
	 */
	public ExperimentRunner() {
	}

    /**
     * Étape 4.a : étude paramétrique sur les 6 premières classes (valeurs de k,
     * distances, protocoles de découpage et pureté de k-means).
     *
     * @param datasets6 Les jeux de données limités à 6 classes.
     * @param methods Les noms des méthodes.
     */
    public static void runStep4a(Map<String, List<DataLoader.Sample>> datasets6, String[] methods) {
        int numClasses = 6;
        System.out.println("\n=======================================================");
        System.out.println("=== ETAPE 4.a : ETUDE PARAMETRIQUE & PROTOCOLES (6 CL.) ===");
        System.out.println("=======================================================");

        // 1. Comparaison Distance L1 vs L2 et variation de k (LOOCV)
        int[] kValues = {1, 3, 5, 7};
        Distance.Metric[] metrics = {Distance.Metric.L1, Distance.Metric.L2};

        System.out.println("\n1) Taux de reconnaissance LOOCV selon k et la distance (L1 vs L2) :");
        System.out.printf("%-15s | %-8s | %-8s | %-8s | %-8s%n", "Methode (Dist)", "k=1", "k=3", "k=5", "k=7");
        System.out.println("-----------------------------------------------------------");

        for (Distance.Metric metric : metrics) {
            for (String method : methods) {
                System.out.printf("%-15s", method.toUpperCase() + " (" + metric + ")");
                for (int k : kValues) {
                    double acc = Evaluator.evaluateKNN_LOOCV(datasets6.get(method), numClasses, k, metric).accuracy * 100.0;
                    System.out.printf(" | %6.2f%%", acc);
                }
                System.out.println();
            }
            // Vote majoritaire
            System.out.printf("%-15s", "VOTE (" + metric + ")");
            for (int k : kValues) {
                double acc = Evaluator.evaluateMajorityVote_LOOCV(datasets6, numClasses, k, metric).accuracy * 100.0;
                System.out.printf(" | %6.2f%%", acc);
            }
            System.out.println("\n-----------------------------------------------------------");
        }

        // 2. Comparaison des protocoles de découpage : LOOCV vs Stratified 4-Fold vs Stratified 3-Fold (k=3, L2)
        System.out.println("\n2) Impact du protocole de decoupage (k=3, L2) :");
        System.out.printf("%-15s | %-12s | %-15s | %-15s%n", "Methode", "LOOCV (11/1)", "4-Fold (9/3)", "3-Fold (8/4)");
        System.out.println("------------------------------------------------------------------");
        for (String method : methods) {
            double loocv = Evaluator.evaluateKNN_LOOCV(datasets6.get(method), numClasses, 3, Distance.Metric.L2).accuracy * 100.0;
            double fold4 = Evaluator.evaluateKNN_StratifiedKFold(datasets6.get(method), numClasses, 4, 3, Distance.Metric.L2).accuracy * 100.0;
            double fold3 = Evaluator.evaluateKNN_StratifiedKFold(datasets6.get(method), numClasses, 3, 3, Distance.Metric.L2).accuracy * 100.0;
            System.out.printf("%-15s | %10.2f%% | %13.2f%% | %13.2f%%%n",
                    method.toUpperCase(), loocv, fold4, fold3);
        }

        // 3. Évaluation non supervisée k-means (moyenne sur 20 initialisations aléatoires)
        int runs = 20;
        System.out.println("\n3) Performance k-means (K=6, moyennes sur 20 initialisations) :");
        for (String method : methods) {
            double sumAccuracy = 0.0;
            double sumF1 = 0.0;
            for (int r = 0; r < runs; r++) {
                Evaluator.ClassificationMetrics m = Evaluator.evaluateKMeans(
                        datasets6.get(method), numClasses, 100, 100L + r);
                sumAccuracy += m.accuracy; // Égal à la pureté avec l'association majoritaire
                sumF1 += m.macroFMeasure;
            }
            System.out.printf("Methode %-5s : Purete moyenne = %.2f%% | Macro-F1 moyenne = %.4f%n",
                    method.toUpperCase(), sumAccuracy / runs * 100.0, sumF1 / runs);
        }
    }

    /**
     * Étape 4.b : compare le k-NN (2.a) et le vote majoritaire (2.c) sur 6, 12 et
     * 18 classes, puis exporte les taux de reconnaissance.
     *
     * @param rootFolder Le dossier racine des données.
     * @param methodFolders La correspondance entre méthode et sous-dossier.
     * @param methods Les noms des méthodes.
     * @param k Le nombre de voisins.
     * @param metric La métrique de distance.
     * @throws IOException En cas d'erreur de lecture ou d'écriture.
     */
    public static void runStep4b(String rootFolder, Map<String, String> methodFolders, String[] methods, int k, Distance.Metric metric) throws IOException {
        System.out.println("\n=======================================================");
        System.out.printf("=== ETAPE 4.b : PASSAGE A L'ECHELLE (6, 12, 18 CLASSES) [k=%d, %s] ===%n", k, metric);
        System.out.println("=======================================================");

        int[] classCounts = {6, 12, 18};
        // Une ligne par méthode, plus une pour le vote ; une colonne par taille
        double[][] results = new double[methods.length + 1][classCounts.length];

        for (int sIdx = 0; sIdx < classCounts.length; sIdx++) {
            int numClasses = classCounts[sIdx];
            Map<String, List<DataLoader.Sample>> datasets = new LinkedHashMap<>();

            for (int mIdx = 0; mIdx < methods.length; mIdx++) {
                String method = methods[mIdx];
                String dataFolder = Paths.get(rootFolder, methodFolders.get(method)).toString();
                List<DataLoader.Sample> data = DataLoader.loadDataset(dataFolder, method, numClasses);
                datasets.put(method, data);

                results[mIdx][sIdx] = Evaluator.evaluateKNN_LOOCV(data, numClasses, k, metric).accuracy * 100.0;
            }
            // Vote majoritaire (2.c)
            results[methods.length][sIdx] = Evaluator.evaluateMajorityVote_LOOCV(datasets, numClasses, k, metric).accuracy * 100.0;
        }

        System.out.printf("%-18s | %-12s | %-12s | %-12s | %-12s%n",
                "Approche", "6 classes", "12 classes", "18 classes", "Chute (6->18)");
        System.out.println("----------------------------------------------------------------------------");

        for (int mIdx = 0; mIdx < methods.length; mIdx++) {
            double drop = results[mIdx][2] - results[mIdx][0];
            System.out.printf("2.a k-NN %-9s | %10.2f%% | %10.2f%% | %10.2f%% | %+10.2f%%%n",
                    methods[mIdx].toUpperCase(), results[mIdx][0], results[mIdx][1], results[mIdx][2], drop);
        }
        double voteDrop = results[methods.length][2] - results[methods.length][0];
        System.out.printf("2.c Vote Majorit.  | %10.2f%% | %10.2f%% | %10.2f%% | %+10.2f%%%n",
                results[methods.length][0], results[methods.length][1], results[methods.length][2], voteDrop);

        // Export CSV pour graphiques Excel/Python
        exportScalingCSV("scaling_6_12_18.csv", methods, results);
    }

    /**
     * Exporte les points des courbes Précision/Rappel (étape 3.c) au format CSV.
     *
     * @param filename Le nom du fichier de sortie.
     * @param datasets6 Les jeux de données limités à 6 classes.
     * @param methods Les noms des méthodes.
     * @param metric La métrique de distance.
     * @throws IOException Si le fichier ne peut pas être écrit.
     */
    public static void exportPRCurvesCSV(String filename, Map<String, List<DataLoader.Sample>> datasets6, String[] methods, Distance.Metric metric) throws IOException {
        Map<String, Evaluator.PRCurveResult> curves = new LinkedHashMap<>();
        for (String m : methods) {
            curves.put(m.toUpperCase(), Evaluator.computePRCurveKNN(datasets6.get(m), 12, metric));
        }
        curves.put("VOTE_MAJORITAIRE", Evaluator.computePRCurveMajorityVote(datasets6, 12, metric));

        try (PrintWriter pw = new PrintWriter(new FileWriter(filename))) {
            pw.print("Rang");
            for (String name : curves.keySet()) {
                pw.print(";" + name + "_Rappel;" + name + "_Precision");
            }
            pw.println();

            for (int r = 0; r < 12; r++) {
                pw.print(r + 1);
                for (Evaluator.PRCurveResult res : curves.values()) {
                    pw.printf(Locale.US, ";%.4f;%.4f", res.meanRecall[r], res.meanPrecision[r]);
                }
                pw.println();
            }
        }
        System.out.println("\n[Export CSV] Courbes Precision/Rappel exportees dans : " + filename);
    }

    /**
     * Exporte les taux de reconnaissance sur 6, 12 et 18 classes au format CSV.
     *
     * @param filename Le nom du fichier de sortie.
     * @param methods Les noms des méthodes.
     * @param results Les taux (en %) ; la dernière ligne correspond au vote majoritaire.
     * @throws IOException Si le fichier ne peut pas être écrit.
     */
    private static void exportScalingCSV(String filename, String[] methods, double[][] results) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(filename))) {
            pw.println("Methode;6_classes;12_classes;18_classes");
            for (int mIdx = 0; mIdx < methods.length; mIdx++) {
                pw.printf(Locale.US, "kNN_%s;%.2f;%.2f;%.2f%n",
                        methods[mIdx].toUpperCase(), results[mIdx][0], results[mIdx][1], results[mIdx][2]);
            }
            pw.printf(Locale.US, "Vote_Majoritaire;%.2f;%.2f;%.2f%n",
                    results[methods.length][0], results[methods.length][1], results[methods.length][2]);
        }
        System.out.println("[Export CSV] Resultats 6/12/18 classes exportes dans : " + filename);
    }
}