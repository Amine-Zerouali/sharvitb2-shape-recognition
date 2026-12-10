import java.util.*;

/**
 * Classification non supervisée par l'algorithme des k-moyennes (k-means),
 * avec la distance euclidienne.
 */
public class KMeansClusterer {
	/**
	 * Constructeur de KMeansClusterer.
	 */
	public KMeansClusterer() {
	}
	
    /** Regroupe les résultats d'une exécution de k-means. */
    public static class ClusteringResult {
    	/**
    	 * Constructeur de ClusteringResult.
    	 */
    	public ClusteringResult() {
    	}
    	
        /** L'indice du cluster (0 à K-1) de chaque échantillon. */
        public int[] assignments;
        /** Les coordonnées des K centroïdes. */
        public double[][] centroids;
        /** La somme des erreurs quadratiques (Sum of Squared Errors). */
        public double sse;
        /** Le nombre d'itérations effectuées. */
        public int iterations;
    }

    /**
     * Partitionne les données en k clusters. L'algorithme s'arrête quand les
     * affectations ne changent plus ou après le nombre maximal d'itérations.
     *
     * @param data Les échantillons à regrouper (liste non vide).
     * @param k Le nombre de clusters (au plus le nombre d'échantillons).
     * @param maxIterations Le nombre maximal d'itérations.
     * @param seed La graine aléatoire, pour obtenir des résultats reproductibles.
     * @return Les affectations, les centroïdes, la SSE et le nombre d'itérations.
     */
    public static ClusteringResult fit(List<DataLoader.Sample> data, int k, int maxIterations, long seed) {
        int n = data.size();
        int dim = data.get(0).features.length;
        Random rand = new Random(seed);

        // 1. Initialisation aléatoire des K centroïdes à partir de K échantillons distincts
        double[][] centroids = new double[k][dim];
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < n; i++) indices.add(i);
        Collections.shuffle(indices, rand);

        for (int c = 0; c < k; c++) {
            centroids[c] = Arrays.copyOf(data.get(indices.get(c)).features, dim);
        }

        int[] assignments = new int[n];
        Arrays.fill(assignments, -1);

        boolean changed = true;
        int iter = 0;

        // 4. Boucle jusqu'à stabilisation
        while (changed && iter < maxIterations) {
            changed = false;
            iter++;

            // 2. Affectation de chaque échantillon au centroïde le plus proche (distance L2)
            for (int i = 0; i < n; i++) {
                double bestDist = Double.MAX_VALUE;
                int bestCluster = 0;
                for (int c = 0; c < k; c++) {
                    double dist = Distance.compute(data.get(i).features, centroids[c], Distance.Metric.L2);
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestCluster = c;
                    }
                }
                if (assignments[i] != bestCluster) {
                    assignments[i] = bestCluster;
                    changed = true;
                }
            }

            if (!changed) break;

            // 3. Recalcul des nouveaux centroïdes (barycentres)
            double[][] newCentroids = new double[k][dim];
            int[] counts = new int[k];

            for (int i = 0; i < n; i++) {
                int c = assignments[i];
                counts[c]++;
                double[] feat = data.get(i).features;
                for (int d = 0; d < dim; d++) {
                    newCentroids[c][d] += feat[d];
                }
            }

            for (int c = 0; c < k; c++) {
                if (counts[c] > 0) {
                    for (int d = 0; d < dim; d++) {
                        centroids[c][d] = newCentroids[c][d] / counts[c];
                    }
                } else {
                    // Si un cluster devient vide, on le réinitialise sur un point aléatoire
                    centroids[c] = Arrays.copyOf(data.get(rand.nextInt(n)).features, dim);
                }
            }
        }

        // Calcul de la SSE finale : somme des carrés des distances aux centroïdes
        double sse = 0.0;
        for (int i = 0; i < n; i++) {
            double dist = Distance.compute(data.get(i).features, centroids[assignments[i]], Distance.Metric.L2);
            sse += dist * dist;
        }

        ClusteringResult res = new ClusteringResult();
        res.assignments = assignments;
        res.centroids = centroids;
        res.sse = sse;
        res.iterations = iter;
        return res;
    }
}