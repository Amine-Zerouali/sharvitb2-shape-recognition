import java.util.*;

/**
 * Fusionne les décisions des classifieurs k-NN (un par descripteur)
 * au moyen d'un vote majoritaire.
 */
public class MajorityVoteClassifier {
	/**
	 * Constructeur de MajorityVoteClassifier.
	 */
	public MajorityVoteClassifier() {
	}
	
    /**
     * Prédit la classe d'un échantillon en combinant les prédictions k-NN de toutes
     * les méthodes. En cas d'égalité de votes, on retient la classe associée à la
     * plus petite distance au plus proche voisin, divisée par la dimension du vecteur.
     *
     * @param queryIndex L'indice de l'échantillon testé (listes alignées dans le même ordre).
     * @param trainIndices Les indices des échantillons d'apprentissage.
     * @param allDatasets Les jeux de données, indexés par nom de méthode.
     * @param k Le nombre de voisins consultés.
     * @param metric La métrique de distance.
     * @return La classe prédite.
     */
    public static int predict(
            int queryIndex,
            List<Integer> trainIndices,
            Map<String, List<DataLoader.Sample>> allDatasets,
            int k,
            Distance.Metric metric) {

        Map<Integer, Integer> methodVotes = new HashMap<>();
        Map<Integer, Double> bestNormalizedDist = new HashMap<>();

        for (Map.Entry<String, List<DataLoader.Sample>> entry : allDatasets.entrySet()) {
            List<DataLoader.Sample> dataset = entry.getValue();
            DataLoader.Sample query = dataset.get(queryIndex);

            // Construction de l'ensemble d'apprentissage pour cette méthode
            List<DataLoader.Sample> trainSet = new ArrayList<>(trainIndices.size());
            for (int idx : trainIndices) {
                trainSet.add(dataset.get(idx));
            }

            // Prédiction k-NN pour cette méthode
            int predictedClass = KNNClassifier.predict(query, trainSet, k, metric);
            methodVotes.put(predictedClass, methodVotes.getOrDefault(predictedClass, 0) + 1);

            // Distance au plus proche voisin (toutes classes confondues),
            // divisée par la dimension du vecteur pour le départage
            List<KNNClassifier.Neighbor> neighbors = KNNClassifier.getSortedNeighbors(query, trainSet, metric);
            double normDist = neighbors.get(0).distance / query.features.length;
            bestNormalizedDist.merge(predictedClass, normDist, Math::min);
        }

        // Recherche de la classe majoritaire parmi les 5 méthodes
        int bestClass = -1;
        int maxVotes = -1;
        double lowestDist = Double.MAX_VALUE;

        for (Map.Entry<Integer, Integer> entry : methodVotes.entrySet()) {
            int c = entry.getKey();
            int votes = entry.getValue();
            double dist = bestNormalizedDist.get(c);

            if (votes > maxVotes || (votes == maxVotes && dist < lowestDist)) {
                maxVotes = votes;
                bestClass = c;
                lowestDist = dist;
            }
        }
        return bestClass;
    }
}