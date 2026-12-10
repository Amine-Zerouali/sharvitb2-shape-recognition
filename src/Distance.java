/**
 * Classe utilitaire regroupant les calculs de distance entre deux vecteurs
 * de caractéristiques.
 */
public class Distance {

    /** Les mesures de distance disponibles. */
    public enum Metric {
        /** Distance de Manhattan : somme des écarts absolus. */
        L1,
        /** Distance euclidienne : racine de la somme des écarts au carré. */
        L2
    }
    
    /**
     * Constructeur de Distance.
     */
    public Distance() {
    }

    /**
     * Calcule la distance entre deux vecteurs selon la métrique choisie.
     *
     * @param a Le premier vecteur.
     * @param b Le second vecteur.
     * @param metric La métrique à utiliser (L1 ou L2).
     * @return La distance entre les deux vecteurs (positive ou nulle).
     * @throws IllegalArgumentException Si les vecteurs n'ont pas la même dimension.
     */
    public static double compute(double[] a, double[] b, Metric metric) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("Les vecteurs doivent avoir la même dimension.");
        }
        double sum = 0.0;
        if (metric == Metric.L1) {
            for (int i = 0; i < a.length; i++) {
                sum += Math.abs(a[i] - b[i]);
            }
            return sum;
        } else { // L2 (euclidienne)
            for (int i = 0; i < a.length; i++) {
                double diff = a[i] - b[i];
                sum += diff * diff;
            }
            return Math.sqrt(sum);
        }
    }
}