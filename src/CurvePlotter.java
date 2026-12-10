import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;

/**
 * Trace les courbes à partir des fichiers CSV exportés.
 * Chaque graphique est enregistré au format PNG (utilisable dans le dossier)
 * puis affiché dans une fenêtre si un écran est disponible.
 */
public class CurvePlotter {
    /** Largeur du graphique en pixels. */
    private static final int WIDTH = 900;
    /** Hauteur du graphique en pixels. */
    private static final int HEIGHT = 560;
    /** Position du bord gauche de la zone de tracé. */
    private static final int LEFT = 80;
    /** Position du bord haut de la zone de tracé. */
    private static final int TOP = 60;
    /** Largeur de la zone de tracé. */
    private static final int PLOT_W = 590;
    /** Hauteur de la zone de tracé. */
    private static final int PLOT_H = 430;
    /** Une couleur par série, toujours dans le même ordre. */
    private static final Color[] COLORS = {
        new Color(0x257DE0), new Color(0xF47230), new Color(0x00B894),
        new Color(0xF2A600), new Color(0xEE7FAC), new Color(0x008A17)
    };

    /** Une courbe : son nom et les coordonnées de ses points. */
    private static class Series {
        /** Le nom affiché dans la légende. */
        private final String name;
        /** Les abscisses. */
        private final double[] x;
        /** Les ordonnées. */
        private final double[] y;

        /**
         * Construit une courbe vide de la taille donnée.
         *
         * @param name Le nom de la courbe.
         * @param size Le nombre de points.
         */
        private Series(String name, int size) {
            this.name = name;
            this.x = new double[size];
            this.y = new double[size];
        }
    }

    /** Constructeur privé : classe non instanciable. */
    private CurvePlotter() {
    }

    /**
     * Trace les courbes Précision/Rappel à partir du CSV de l'étape 3.c.
     *
     * @param csvFile Le fichier au format Rang;X_Rappel;X_Precision;...
     * @param b Indique si le graphique doit être affiché à l'écran.
     * @throws IOException Si le fichier ne peut pas être lu ou l'image écrite.
     */
    public static void plotPrecisionRecall(String csvFile, boolean b) throws IOException {
        List<String[]> rows = readCSV(csvFile);
        String[] header = rows.get(0);
        int points = rows.size() - 1;
        List<Series> series = new ArrayList<>();

        // Les colonnes vont par paires (rappel, précision) après la colonne du rang
        for (int col = 1; col + 1 < header.length; col += 2) {
            Series s = new Series(header[col].replace("_Rappel", "").replace('_', ' '), points);
            for (int i = 0; i < points; i++) {
                s.x[i] = Double.parseDouble(rows.get(i + 1)[col]);
                s.y[i] = Double.parseDouble(rows.get(i + 1)[col + 1]);
            }
            series.add(s);
        }

        String[] ticks = {"0.0", "0.2", "0.4", "0.6", "0.8", "1.0"};
        double[] positions = {0, 0.2, 0.4, 0.6, 0.8, 1.0};
        BufferedImage image = draw("Courbes Précision/Rappel (6 classes, K=12)",
                "Rappel", "Précision", series, 0, 1, positions, ticks, 1.0, ticks);
        saveAndShow(image, csvFile);
    }

    /**
     * Trace le taux de reconnaissance selon le nombre de classes (étape 4.b).
     *
     * @param csvFile Le fichier au format Methode;6_classes;12_classes;18_classes.
     * @param b Indique si le graphique doit être affiché à l'écran.
     * @throws IOException Si le fichier ne peut pas être lu ou l'image écrite.
     */
    public static void plotScaling(String csvFile, boolean b) throws IOException {
        List<String[]> rows = readCSV(csvFile);
        double[] classes = {6, 12, 18};
        List<Series> series = new ArrayList<>();

        for (int r = 1; r < rows.size(); r++) {
            Series s = new Series(rows.get(r)[0].replace('_', ' '), classes.length);
            for (int i = 0; i < classes.length; i++) {
                s.x[i] = classes[i];
                s.y[i] = Double.parseDouble(rows.get(r)[i + 1]);
            }
            series.add(s);
        }

        BufferedImage image = draw("Taux de reconnaissance selon le nombre de classes",
                "Nombre de classes", "Taux de reconnaissance (%)", series,
                5, 19, classes, new String[] {"6", "12", "18"},
                100.0, new String[] {"0", "20", "40", "60", "80", "100"});
        saveAndShow(image, csvFile);
    }

    /**
     * Lit un fichier CSV séparé par des points-virgules.
     *
     * @param csvFile Le nom du fichier.
     * @return Les lignes non vides, découpées en colonnes (en-tête compris).
     * @throws IOException Si le fichier ne peut pas être lu.
     */
    private static List<String[]> readCSV(String csvFile) throws IOException {
        List<String[]> rows = new ArrayList<>();
        for (String line : Files.readAllLines(Paths.get(csvFile))) {
            if (!line.trim().isEmpty()) rows.add(line.trim().split(";"));
        }
        return rows;
    }

    /**
     * Dessine un graphique en courbes. L'axe vertical part toujours de 0.
     * L'image est produite en double résolution pour rester nette à l'impression.
     *
     * @param title Le titre.
     * @param xLabel Le nom de l'axe horizontal.
     * @param yLabel Le nom de l'axe vertical.
     * @param series Les courbes à tracer.
     * @param xMin La plus petite abscisse affichée.
     * @param xMax La plus grande abscisse affichée.
     * @param xTicks Les abscisses graduées.
     * @param xTickLabels Les textes de ces graduations.
     * @param yMax La plus grande ordonnée affichée.
     * @param yTickLabels Les textes des graduations verticales, régulièrement espacées.
     * @return L'image du graphique.
     */
    private static BufferedImage draw(String title, String xLabel, String yLabel, List<Series> series,
            double xMin, double xMax, double[] xTicks, String[] xTickLabels,
            double yMax, String[] yTickLabels) {
        BufferedImage image = new BufferedImage(WIDTH * 2, HEIGHT * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.scale(2, 2);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, WIDTH, HEIGHT);

        g.setColor(new Color(0x191919));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
        g.drawString(title, LEFT, 32);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        FontMetrics fm = g.getFontMetrics();

        // Grille horizontale et graduations verticales
        for (int i = 0; i < yTickLabels.length; i++) {
            int y = TOP + PLOT_H - i * PLOT_H / (yTickLabels.length - 1);
            g.setColor(new Color(i == 0 ? 0xC2C2C2 : 0xE7E7E7));
            g.drawLine(LEFT, y, LEFT + PLOT_W, y);
            g.setColor(new Color(0x666666));
            g.drawString(yTickLabels[i], LEFT - 10 - fm.stringWidth(yTickLabels[i]), y + 4);
        }

        // Graduations horizontales
        for (int i = 0; i < xTicks.length; i++) {
            int x = (int) Math.round(LEFT + (xTicks[i] - xMin) / (xMax - xMin) * PLOT_W);
            g.drawString(xTickLabels[i], x - fm.stringWidth(xTickLabels[i]) / 2, TOP + PLOT_H + 20);
        }

        // Noms des axes
        g.drawString(xLabel, LEFT + (PLOT_W - fm.stringWidth(xLabel)) / 2, TOP + PLOT_H + 45);
        AffineTransform old = g.getTransform();
        g.rotate(-Math.PI / 2);
        g.drawString(yLabel, -(TOP + (PLOT_H + fm.stringWidth(yLabel)) / 2), 25);
        g.setTransform(old);

        // Courbes et légende : couleur et forme du marqueur distinguent les séries
        for (int s = 0; s < series.size(); s++) {
            Series current = series.get(s);
            g.setColor(COLORS[s % COLORS.length]);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            Path2D path = new Path2D.Double();
            double[] px = new double[current.x.length];
            double[] py = new double[current.x.length];
            for (int i = 0; i < current.x.length; i++) {
                px[i] = LEFT + (current.x[i] - xMin) / (xMax - xMin) * PLOT_W;
                py[i] = TOP + PLOT_H - current.y[i] / yMax * PLOT_H;
                if (i == 0) path.moveTo(px[i], py[i]);
                else path.lineTo(px[i], py[i]);
            }
            g.draw(path);
            for (int i = 0; i < px.length; i++) drawMarker(g, s, px[i], py[i]);

            int legendY = TOP + 20 + s * 26;
            g.drawLine(LEFT + PLOT_W + 25, legendY, LEFT + PLOT_W + 55, legendY);
            drawMarker(g, s, LEFT + PLOT_W + 40, legendY);
            g.setColor(new Color(0x191919));
            g.drawString(current.name, LEFT + PLOT_W + 65, legendY + 4);
        }
        g.dispose();
        return image;
    }

    /**
     * Dessine le marqueur d'une série (rond, carré, triangle, losange, croix ou plus).
     *
     * @param g Le contexte graphique, déjà réglé sur la couleur de la série.
     * @param type Le numéro de la série.
     * @param x L'abscisse du centre.
     * @param y L'ordonnée du centre.
     */
    private static void drawMarker(Graphics2D g, int type, double x, double y) {
        double r = 4.5;
        switch (type % 6) {
            case 0:
                g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
                break;
            case 1:
                g.fill(new Rectangle2D.Double(x - r, y - r, 2 * r, 2 * r));
                break;
            case 2:
            case 3:
                Path2D p = new Path2D.Double();
                p.moveTo(x, y - r - 1);
                if (type % 6 == 2) {
                    p.lineTo(x + r + 1, y + r);
                    p.lineTo(x - r - 1, y + r);
                } else {
                    p.lineTo(x + r + 1, y);
                    p.lineTo(x, y + r + 1);
                    p.lineTo(x - r - 1, y);
                }
                p.closePath();
                g.fill(p);
                break;
            case 4:
                g.draw(new Line2D.Double(x - r, y - r, x + r, y + r));
                g.draw(new Line2D.Double(x - r, y + r, x + r, y - r));
                break;
            default:
                g.draw(new Line2D.Double(x - r - 1, y, x + r + 1, y));
                g.draw(new Line2D.Double(x, y - r - 1, x, y + r + 1));
        }
    }

    /**
     * Enregistre l'image en PNG à côté du CSV puis l'affiche dans une fenêtre.
     *
     * @param image Le graphique.
     * @param csvFile Le fichier CSV d'origine, dont le nom est réutilisé.
     * @throws IOException Si l'image ne peut pas être écrite.
     */
    private static void saveAndShow(BufferedImage image, String csvFile) throws IOException {
        String pngFile = csvFile.replace(".csv", ".png");
        ImageIO.write(image, "png", new File(pngFile));
        System.out.println("[Graphique] Courbes enregistrees dans : " + pngFile);

        if (GraphicsEnvironment.isHeadless()) return; // Pas d'écran : PNG uniquement

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame(pngFile);
            Image scaled = image.getScaledInstance(WIDTH, HEIGHT, Image.SCALE_SMOOTH);
            frame.add(new JScrollPane(new JLabel(new ImageIcon(scaled))));
            frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            frame.pack();
            frame.setLocationByPlatform(true);
            frame.setVisible(true);
        });
    }
}
