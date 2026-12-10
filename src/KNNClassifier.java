import java.util.*;

/** Classifieur des k plus proches voisins (k-NN). */
public class KNNClassifier {
	/**
	 * Constructeur de KNNClassifier.
	 */
	public KNNClassifier() {
	}
	
    /**
     * Associe un échantillon d'apprentissage à sa distance au point testé.
     * L'ordre naturel va du plus proche au plus lointain.
     */
    public static class Neighbor implements Comparable<Neighbor> {
        /** L'échantillon d'apprentissage. */
        public final DataLoader.Sample sample;
        /** Sa distance à l'échantillon testé. */
        public final double distance;
        
        /**
         * Construit un voisin.
         *
         * @param sample L'échantillon d'apprentissage.
         * @param distance Sa distance à l'échantillon testé.
         */
        public Neighbor(DataLoader.Sample sample, double distance) {
            this.sample = sample;
            this.distance = distance;
        }

        /**
         * Compare deux voisins selon leur distance.
         *
         * @param other Le voisin à comparer.
         * @return Une valeur négative, nulle ou positive selon que ce voisin est
         * plus proche, à égale distance ou plus loin que l'autre.
         */
        @Override
        public int compareTo(Neighbor other) {
            return Double.compare(this.distance, other.distance);
        }
    }

    /**
     * Retourne tous les échantillons d'apprentissage triés du plus proche au plus loin.
     * Sert aussi aux courbes Précision/Rappel de l'étape 3.c (K=12).
     *
     * @param query L'échantillon testé.
     * @param trainSet L'ensemble d'apprentissage.
     * @param metric La métrique de distance.
     * @return La liste triée des voisins.
     */
    public static List<Neighbor> getSortedNeighbors(DataLoader.Sample query, List<DataLoader.Sample> trainSet, Distance.Metric metric) {
        List<Neighbor> neighbors = new ArrayList<>(trainSet.size());
        for (DataLoader.Sample trainSample : trainSet) {
            double dist = Distance.compute(query.features, trainSample.features, metric);
            neighbors.add(new Neighbor(trainSample, dist));
        }
        Collections.sort(neighbors);
        return neighbors;
    }

    /**
     * Prédit la classe d'un échantillon par vote des k plus proches voisins.
     * En cas d'égalité de votes, la classe ayant le voisin le plus proche l'emporte.
     *
     * @param query L'échantillon testé.
     * @param trainSet L'ensemble d'apprentissage.
     * @param k Le nombre de voisins consultés.
     * @param metric La métrique de distance.
     * @return La classe prédite, ou -1 si aucun voisin n'est consulté.
     */
    public static int predict(DataLoader.Sample query, List<DataLoader.Sample> trainSet, int k, Distance.Metric metric) {
        List<Neighbor> neighbors = getSortedNeighbors(query, trainSet, metric);
        int limit = Math.min(k, neighbors.size());

        // Comptage des votes par classe et mémorisation de la distance minimale par classe (pour départager les égalités)
        Map<Integer, Integer> voteCounts = new HashMap<>();
        Map<Integer, Double> minDistances = new HashMap<>();

        for (int i = 0; i < limit; i++) {
            Neighbor n = neighbors.get(i);
            int c = n.sample.classId;
            voteCounts.put(c, voteCounts.getOrDefault(c, 0) + 1);
            minDistances.putIfAbsent(c, n.distance); // Le premier rencontré est le plus proche car la liste est triée
        }

        // Recherche de la classe gagnante (votes, puis distance minimale)
        int bestClass = -1;
        int maxVotes = -1;
        double bestMinDist = Double.MAX_VALUE;

        for (Map.Entry<Integer, Integer> entry : voteCounts.entrySet()) {
            int c = entry.getKey();
            int votes = entry.getValue();
            double minDist = minDistances.get(c);

            if (votes > maxVotes || (votes == maxVotes && minDist < bestMinDist)) {
                maxVotes = votes;
                bestClass = c;
                bestMinDist = minDist;
            }
        }
        return bestClass;
    }
}