import java.io.*; // IOException
import java.nio.file.*; // Files, Path, Paths
import java.util.*; // List, ArrayList

/** Charge les vecteurs de caractéristiques stockés dans des fichiers texte. */
public class DataLoader {
    /** Un échantillon : sa classe, son numéro dans la classe et son vecteur. */
    public static class Sample {
        /** Le numéro de la classe, de 1 à 18. */
        public int classId;
        /** Le numéro de l'échantillon dans sa classe, de 1 à 12. */
        public int sampleId;
        /** Les coordonnées du vecteur de caractéristiques. */
        public double[] features;

        /**
         * Construit un échantillon.
         *
         * @param classId Le numéro de la classe.
         * @param sampleId Le numéro de l'échantillon dans la classe.
         * @param features Le vecteur de caractéristiques.
         */
        public Sample(int classId, int sampleId, double[] features) {
            this.classId = classId;
            this.sampleId = sampleId;
            this.features = features;
        }
    }
    
    /**
     * Constructeur de DataLoader.
     */
    public DataLoader() {
    }

    /**
     * Lit un fichier contenant une valeur numérique par ligne.
     * Les lignes vides sont ignorées.
     *
     * @param filepath Le chemin du fichier.
     * @return Le vecteur lu.
     * @throws IOException Si le fichier ne peut pas être lu.
     */
    public static double[] loadFeatureFile(Path filepath) throws IOException {
        List<String> lines = Files.readAllLines(filepath);
        List<Double> values = new ArrayList<>();
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                values.add(Double.parseDouble(trimmed));
            }
        }
        return values.stream().mapToDouble(Double::doubleValue).toArray();
    }

    /**
     * Charge les 12 échantillons de chacune des premières classes pour une méthode.
     * Les fichiers suivent le format sXXnYYY.methode (ex: s01n001.art).
     *
     * @param folder Le dossier contenant les fichiers de la méthode.
     * @param method L'extension des fichiers (art, gfd, zrk, yng ou sa).
     * @param numClasses Le nombre de classes à charger.
     * @return Les échantillons, triés par classe puis par numéro.
     * @throws IOException Si l'un des fichiers ne peut pas être lu.
     */
    public static List<Sample> loadDataset(String folder, String method, int numClasses) throws IOException {
        List<Sample> dataset = new ArrayList<>();
        
        for (int c = 1; c <= numClasses; c++) {
            for (int s = 1; s <= 12; s++) {
                String filename = String.format("s%02dn%03d.%s", c, s, method);
                Path path = Paths.get(folder, filename);
                double[] features = loadFeatureFile(path);
                dataset.add(new Sample(c, s, features));
            }
        }
        return dataset;
    }
}