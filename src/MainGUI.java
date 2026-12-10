import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;

/**
 * Interface graphique Swing permettant d'exécuter l'ensemble des étapes du
 * projet et de tester des échantillons de manière interactive, tout en
 * s'appuyant directement sur les classes de calcul du projet.
 *
 * <p>Particularités de cette interface :
 * <ul>
 *   <li>les calculs tournent dans un {@link SwingWorker} : le fil Swing (EDT)
 *       n'est jamais bloqué et les composants ne sont lus qu'avant le lancement
 *       de la tâche, jamais depuis le fil de fond ;</li>
 *   <li>la sortie console ({@code System.out}) est redirigée vers l'onglet
 *       « Console &amp; rapports » ;</li>
 *   <li>un onglet « Voisins du test » montre, pour un échantillon choisi, les
 *       voisins classés par distance et ceux qui participent réellement au vote ;</li>
 *   <li>chaque courbe a son propre onglet, l'image s'ajuste à la fenêtre ;</li>
 *   <li>le dossier racine peut être glissé-déposé sur la fenêtre.</li>
 * </ul>
 */
public class MainGUI extends JFrame {
	/**
	 * Identifiant de version utilisé lors de la sérialisation de la classe.
	 */
	private static final long serialVersionUID = 1L;
	
    /** Les cinq descripteurs de forme (extensions des fichiers de données). */
    private static final String[] METHODS = {"art", "gfd", "zrk", "yng", "sa"};
    /** Nombre de classes utilisées pour les étapes 1 à 4.a et le test interactif. */
    private static final int NUM_CLASSES = 6;
    /** Fichier CSV des courbes Précision/Rappel (étape 3.c). */
    private static final String PR_CSV = "pr_curves_6classes.csv";
    /** Fichier CSV du passage à l'échelle (étape 4.b). */
    private static final String SCALING_CSV = "scaling_6_12_18.csv";
    /** Image PNG des courbes Précision/Rappel, écrite par CurvePlotter. */
    private static final String PR_PNG = "pr_curves_6classes.png";
    /** Image PNG du passage à l'échelle, écrite par CurvePlotter. */
    private static final String SCALING_PNG = "scaling_6_12_18.png";
    /** Dossier racine proposé au démarrage (utilisé seulement s'il existe). */
    private static final String DEFAULT_ROOT = "=Signatures";
    /** Nombre de voisins affichés dans l'onglet « Voisins du test ». */
    private static final int NEIGHBORS_SHOWN = 15;

    /** Indice de l'onglet console. */
    private static final int TAB_CONSOLE = 0;
    /** Indice de l'onglet des voisins. */
    private static final int TAB_NEIGHBORS = 1;
    /** Indice de l'onglet des courbes Précision/Rappel. */
    private static final int TAB_PR = 2;
    /** Indice de l'onglet du passage à l'échelle. */
    private static final int TAB_SCALING = 3;

    /** Correspondance entre méthode et sous-dossier du dossier racine. */
    private final Map<String, String> methodFolders = new LinkedHashMap<>();
    /**
     * Jeux de données chargés (6 classes). Vaut null tant que le chargement n'a
     * pas réussi : ainsi aucune étape ne peut travailler sur d'anciennes données.
     */
    private volatile Map<String, List<DataLoader.Sample>> allDatasets;
    /** Copie du dossier racine, prise sur le fil Swing au lancement d'une tâche. */
    private volatile String rootSnapshot = "";
    /** Vrai pendant qu'une tâche tourne (empêche deux calculs en parallèle). */
    private boolean busy = false;

    // Composants de configuration
    /** Champ du dossier racine des données. */
    private JTextField rootFolderField;
    /** Choix de la méthode pour le test interactif. */
    private JComboBox<String> methodCombo;
    /** Choix de k pour le test interactif. */
    private JSpinner kSpinner;
    /** Choix de la distance pour le test interactif. */
    private JComboBox<Distance.Metric> metricCombo;
    /** Choix de l'échantillon testé. */
    private JComboBox<String> sampleCombo;

    // Composants d'affichage et de statut
    /** Zone de texte qui reçoit la sortie console. */
    private JTextArea consoleArea;
    /** Les onglets du centre. */
    private JTabbedPane tabbedPane;
    /** Image des courbes Précision/Rappel. */
    private ImagePanel prImagePanel;
    /** Image du passage à l'échelle. */
    private ImagePanel scalingImagePanel;
    /** Résumé du dernier test interactif. */
    private JLabel neighborSummary;
    /** Tableau des voisins du dernier test interactif. */
    private DefaultTableModel neighborModel;
    /** Classe réelle de l'échantillon du dernier test (pour colorer le tableau). */
    private int neighborQueryClass = -1;
    /** Valeur de k du dernier test (pour mettre en gras les voisins qui votent). */
    private int neighborK = 0;
    /** Texte de la barre de statut. */
    private JLabel statusLabel;
    /** Barre de progression (indéterminée pendant un calcul). */
    private JProgressBar progressBar;
    /** Tous les boutons à désactiver pendant un calcul. */
    private final List<JButton> actionButtons = new ArrayList<>();

    /** Construit la fenêtre, redirige la console et charge les données si possible. */
    public MainGUI() {
        super("Classification & Reconnaissance de Formes");

        methodFolders.put("art", "=ART");
        methodFolders.put("gfd", "=GFD");
        methodFolders.put("zrk", "=Zernike7");
        methodFolders.put("yng", "=Yang");
        methodFolders.put("sa",  "=SA");

        initUI();
        redirectSystemStreams();
        installDropSupport();

        // On charge au démarrage que si le dossier par défaut existe vraiment :
        // sinon on guide l'utilisateur au lieu d'afficher une erreur.
        if (Files.isDirectory(Paths.get(rootFolderField.getText().trim()))) {
            reloadDatasetsAsync();
        } else {
            statusLabel.setText("Choisissez le dossier racine des données.");
            System.out.println("Dossier racine introuvable : \"" + rootFolderField.getText().trim() + "\".");
            System.out.println("Cliquez sur 'Parcourir...' ou glissez le dossier des signatures sur cette fenêtre.");
        }
    }

    // ------------------------------------------------------------------
    // Construction de l'interface
    // ------------------------------------------------------------------

    /** Assemble tous les composants de la fenêtre. */
    private void initUI() {
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setSize(1180, 780);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        // --- 1. HAUT : dossier des données et test interactif ---
        JPanel topContainer = new JPanel(new GridLayout(2, 1, 4, 4));
        topContainer.setBorder(new EmptyBorder(8, 8, 0, 8));

        JPanel folderPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        folderPanel.setBorder(new TitledBorder("Source des données (le dossier peut être glissé sur la fenêtre)"));
        folderPanel.add(new JLabel("Dossier racine :"));
        rootFolderField = new JTextField(DEFAULT_ROOT, 22);
        folderPanel.add(rootFolderField);

        // « Parcourir » est enregistré comme les autres boutons : il est donc
        // désactivé pendant un calcul et ne peut pas lancer un rechargement parallèle.
        JButton browseBtn = registerButton(new JButton("Parcourir..."));
        browseBtn.addActionListener(e -> chooseRootFolder());
        folderPanel.add(browseBtn);

        JButton reloadBtn = registerButton(new JButton("Recharger les données"));
        reloadBtn.addActionListener(e -> reloadDatasetsAsync());
        folderPanel.add(reloadBtn);

        JPanel interactivePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        interactivePanel.setBorder(new TitledBorder("Test interactif personnalisé (6 classes)"));

        interactivePanel.add(new JLabel("Échantillon :"));
        sampleCombo = new JComboBox<>();
        for (int c = 1; c <= NUM_CLASSES; c++) {
            for (int s = 1; s <= 12; s++) {
                sampleCombo.addItem(String.format("s%02dn%03d", c, s));
            }
        }
        interactivePanel.add(sampleCombo);

        interactivePanel.add(new JLabel("Méthode :"));
        methodCombo = new JComboBox<>(new String[]{"ART", "GFD", "ZRK", "YNG", "SA"});
        interactivePanel.add(methodCombo);

        interactivePanel.add(new JLabel("k :"));
        kSpinner = new JSpinner(new SpinnerNumberModel(3, 1, 20, 1));
        interactivePanel.add(kSpinner);

        interactivePanel.add(new JLabel("Distance :"));
        metricCombo = new JComboBox<>(Distance.Metric.values());
        metricCombo.setSelectedItem(Distance.Metric.L2);
        interactivePanel.add(metricCombo);

        JButton customTestBtn = registerButton(new JButton("Tester cet échantillon"));
        customTestBtn.addActionListener(e -> runCustomPrediction());
        interactivePanel.add(customTestBtn);

        topContainer.add(folderPanel);
        topContainer.add(interactivePanel);
        add(topContainer, BorderLayout.NORTH);

        // --- 2. GAUCHE : menu des étapes (équivalent du menu console de Main) ---
        JPanel menuPanel = new JPanel();
        menuPanel.setLayout(new BoxLayout(menuPanel, BoxLayout.Y_AXIS));
        menuPanel.setBorder(new CompoundBorder(
                new EmptyBorder(0, 8, 0, 0),
                new TitledBorder("Étapes du projet")
        ));

        int widest = 0;
        widest = Math.max(widest, addMenuButton(menuPanel, "1. Résumé des données (étape 1)", this::runStep1));
        widest = Math.max(widest, addMenuButton(menuPanel, "2. Tests k-NN, k-means & vote (étape 2)", this::runStep2));
        widest = Math.max(widest, addMenuButton(menuPanel, "3. Évaluation & courbes P/R (étape 3)", this::runStep3));
        widest = Math.max(widest, addMenuButton(menuPanel, "4. Étude des protocoles (étape 4.a)", this::runStep4a));
        widest = Math.max(widest, addMenuButton(menuPanel, "5. Passage 6/12/18 classes (étape 4.b)", this::runStep4b));
        menuPanel.add(Box.createVerticalStrut(10));
        widest = Math.max(widest, addMenuButton(menuPanel, "6. Tout exécuter (étapes 1 à 4.b)", this::runAllSteps));
        widest = Math.max(widest, addMenuButton(menuPanel, "7. Afficher les courbes CSV existantes", this::showExistingCurves));
        // La largeur du menu suit le bouton le plus large : plus aucun libellé coupé,
        // quelle que soit la police du système.
        menuPanel.setPreferredSize(new Dimension(widest + 40, 0));

        menuPanel.add(Box.createVerticalGlue());
        JButton clearBtn = new JButton("Effacer la console");
        clearBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        clearBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        clearBtn.addActionListener(e -> consoleArea.setText(""));
        menuPanel.add(clearBtn);
        add(menuPanel, BorderLayout.WEST);

        // --- 3. CENTRE : un onglet par type de contenu ---
        tabbedPane = new JTabbedPane();
        tabbedPane.setBorder(new EmptyBorder(0, 0, 0, 8));

        consoleArea = new JTextArea();
        consoleArea.setEditable(false);
        consoleArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        consoleArea.setMargin(new Insets(8, 8, 8, 8));
        tabbedPane.addTab("Console & rapports", new JScrollPane(consoleArea));

        tabbedPane.addTab("Voisins du test", buildNeighborsTab());

        prImagePanel = new ImagePanel("Aucune courbe Précision/Rappel générée (étape 3)");
        scalingImagePanel = new ImagePanel("Aucune courbe de passage à l'échelle générée (étape 4.b)");
        tabbedPane.addTab("Courbes Précision/Rappel", prImagePanel);
        tabbedPane.addTab("Passage à l'échelle", scalingImagePanel);

        add(tabbedPane, BorderLayout.CENTER);

        // --- 4. BAS : barre de statut ---
        JPanel statusPanel = new JPanel(new BorderLayout(8, 0));
        statusPanel.setBorder(new EmptyBorder(0, 8, 8, 8));
        statusLabel = new JLabel("Initialisation...");
        progressBar = new JProgressBar();
        progressBar.setPreferredSize(new Dimension(180, 18));
        statusPanel.add(statusLabel, BorderLayout.CENTER);
        statusPanel.add(progressBar, BorderLayout.EAST);
        add(statusPanel, BorderLayout.SOUTH);

        refreshGraphPreviews();
    }

    /**
     * Construit l'onglet qui détaille les voisins du dernier échantillon testé.
     * Les voisins de la même classe que l'échantillon sont en vert, les autres en
     * rouge, et ceux qui comptent dans le vote (rang &lt;= k) sont en gras.
     *
     * @return Le panneau de l'onglet.
     */
    private JPanel buildNeighborsTab() {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setBorder(new EmptyBorder(8, 8, 8, 8));

        neighborSummary = new JLabel("Lancez « Tester cet échantillon » pour voir ses voisins.");
        neighborSummary.setFont(neighborSummary.getFont().deriveFont(Font.BOLD, 14f));
        panel.add(neighborSummary, BorderLayout.NORTH);

        neighborModel = new DefaultTableModel(
                new Object[] {"Rang", "Voisin", "Classe", "Distance", "Compte dans le vote"}, 0) {
        	/**
        	 * Identifiant de version utilisé lors de la sérialisation de la classe.
        	 */
        	private static final long serialVersionUID = 1L;
        	
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(neighborModel);
        table.setRowHeight(24);
        table.setRowSelectionAllowed(false);
        table.setDefaultRenderer(Object.class, new NeighborRenderer());
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    /** Colore chaque ligne du tableau des voisins selon sa classe et son rôle dans le vote. */
    private class NeighborRenderer extends DefaultTableCellRenderer {
    	/**
    	 * Identifiant de version utilisé lors de la sérialisation de la classe.
    	 */
    	private static final long serialVersionUID = 1L;
    	
    	/**
    	 * Constructeur de NeighborRenderer.
    	 */
    	private NeighborRenderer() {
    	    super();
    	}
    	
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            int rank = (Integer) table.getValueAt(row, 0);
            int classId = (Integer) table.getValueAt(row, 2);
            if (column == 2) setText(String.format("S%02d", classId));
            setHorizontalAlignment(SwingConstants.CENTER);
            setForeground(Color.BLACK);
            setBackground(classId == neighborQueryClass ? new Color(0xDFF5E3) : new Color(0xFBE0E0));
            setFont(table.getFont().deriveFont(rank <= neighborK ? Font.BOLD : Font.PLAIN));
            return this;
        }
    }

    /**
     * Panneau qui affiche une image réduite à la taille disponible, en gardant ses
     * proportions. Un texte d'attente est affiché tant qu'aucune image n'est chargée.
     */
    private static class ImagePanel extends JPanel {
    	/**
    	 * Identifiant de version utilisé lors de la sérialisation de la classe.
    	 */
    	private static final long serialVersionUID = 1L;
        /** L'image affichée, ou null. */
        private BufferedImage image;
        /** Le texte affiché quand il n'y a pas d'image. */
        private final String placeholder;

        /**
         * Construit un panneau vide.
         *
         * @param placeholder Le texte d'attente.
         */
        ImagePanel(String placeholder) {
            this.placeholder = placeholder;
            setBackground(Color.WHITE);
            setBorder(new LineBorder(Color.LIGHT_GRAY));
        }

        /**
         * Remplace l'image affichée (à appeler depuis le fil Swing).
         *
         * @param image La nouvelle image.
         */
        void setImage(BufferedImage image) {
            this.image = image;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (image == null) {
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(Color.GRAY);
                g2.drawString(placeholder, (getWidth() - fm.stringWidth(placeholder)) / 2, getHeight() / 2);
            } else {
                double scale = Math.min((double) getWidth() / image.getWidth(),
                                        (double) getHeight() / image.getHeight());
                int w = Math.max(1, (int) (image.getWidth() * scale));
                int h = Math.max(1, (int) (image.getHeight() * scale));
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.drawImage(image, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
            }
            g2.dispose();
        }
    }

    /**
     * Enregistre un bouton dans la liste de ceux qui sont désactivés pendant un calcul.
     *
     * @param btn Le bouton.
     * @return Le même bouton, pour chaîner l'appel.
     */
    private JButton registerButton(JButton btn) {
        actionButtons.add(btn);
        return btn;
    }

    /**
     * Ajoute un bouton d'étape au menu de gauche.
     *
     * @param parent Le panneau du menu.
     * @param label Le libellé du bouton.
     * @param action L'action à exécuter en tâche de fond.
     * @return La largeur souhaitée du bouton, pour dimensionner le menu.
     */
    private int addMenuButton(JPanel parent, String label, ThrowingRunnable action) {
        JButton btn = registerButton(new JButton(label));
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.addActionListener(e -> executeTask(label, action));
        parent.add(btn);
        parent.add(Box.createVerticalStrut(6));
        return btn.getPreferredSize().width;
    }

    // ------------------------------------------------------------------
    // Choix et chargement des données
    // ------------------------------------------------------------------

    /** Ouvre un sélecteur de dossier puis recharge les données. */
    private void chooseRootFolder() {
        JFileChooser chooser = new JFileChooser(new File("."));
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            rootFolderField.setText(chooser.getSelectedFile().getPath());
            reloadDatasetsAsync();
        }
    }

    /** Permet de déposer un dossier sur la fenêtre pour en faire le dossier racine. */
    private void installDropSupport() {
        TransferHandler handler = new TransferHandler() {
        	/**
        	 * Identifiant de version utilisé lors de la sérialisation de la classe.
        	 */
        	private static final long serialVersionUID = 1L;
        	
            @Override
            public boolean canImport(TransferSupport support) {
                return !busy && support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }

            @Override
            @SuppressWarnings("unchecked")
            public boolean importData(TransferSupport support) {
                if (!canImport(support)) return false;
                try {
                    List<File> files = (List<File>) support.getTransferable()
                            .getTransferData(DataFlavor.javaFileListFlavor);
                    if (files.isEmpty()) return false;
                    File dropped = files.get(0);
                    File folder = dropped.isDirectory() ? dropped : dropped.getParentFile();
                    rootFolderField.setText(folder.getPath());
                    reloadDatasetsAsync();
                    return true;
                } catch (Exception ex) {
                    return false;
                }
            }
        };
        ((JComponent) getContentPane()).setTransferHandler(handler);
        rootFolderField.setTransferHandler(handler);
        consoleArea.setTransferHandler(handler);
    }

    /**
     * Recharge les 5 jeux de données en tâche de fond. Les anciennes données sont
     * effacées d'abord : si le chargement échoue, aucune étape ne peut donc
     * utiliser par erreur les données du dossier précédent.
     */
    private void reloadDatasetsAsync() {
        executeTask("Chargement des données", () -> {
            allDatasets = null;
            Map<String, List<DataLoader.Sample>> loaded = new LinkedHashMap<>();
            for (String method : METHODS) {
                String dataFolder = Paths.get(rootSnapshot, methodFolders.get(method)).toString();
                loaded.put(method, DataLoader.loadDataset(dataFolder, method, NUM_CLASSES));
            }
            allDatasets = loaded;
            System.out.println("[OK] Données chargées depuis : " + rootSnapshot);
        });
    }

    /**
     * Retourne les données chargées, ou signale clairement leur absence.
     *
     * @return Les jeux de données (6 classes) indexés par méthode.
     * @throws IllegalStateException Si les données ne sont pas chargées : la tâche
     *         se termine alors en erreur au lieu d'afficher un faux « Terminé ».
     */
    private Map<String, List<DataLoader.Sample>> requireData() {
        Map<String, List<DataLoader.Sample>> data = allDatasets;
        if (data == null) {
            throw new IllegalStateException("Les données ne sont pas chargées. "
                    + "Vérifiez le dossier racine puis cliquez sur « Recharger les données ».");
        }
        return data;
    }

    // ------------------------------------------------------------------
    // Actions correspondant aux étapes (exécutées hors du fil Swing)
    // ------------------------------------------------------------------

    /** Étape 1 : taille et dimension des jeux de données. */
    private void runStep1() {
        Map<String, List<DataLoader.Sample>> data = requireData();
        showTab(TAB_CONSOLE);
        System.out.println("\n=== TEST ETAPE 1 : CHARGEMENT DES DONNEES ===");
        for (String method : METHODS) {
            List<DataLoader.Sample> samples = data.get(method);
            System.out.printf("Methode %-3s : %d echantillons charges | dimension vecteur = %d%n",
                    method.toUpperCase(), samples.size(), samples.get(0).features.length);
        }
    }

    /** Étape 2 : k-NN (2.a), k-means (2.b) et vote majoritaire (2.c) sur s01n001. */
    private void runStep2() {
        Map<String, List<DataLoader.Sample>> data = requireData();
        showTab(TAB_CONSOLE);
        System.out.println("\n=== TEST ETAPE 2.a : k-NN (sur l'echantillon s01n001) ===");
        int queryIdx = 0;
        List<Integer> trainIndices = new ArrayList<>();
        for (int i = 1; i < NUM_CLASSES * 12; i++) trainIndices.add(i);

        for (String method : METHODS) {
            List<DataLoader.Sample> dataset = data.get(method);
            DataLoader.Sample query = dataset.get(queryIdx);
            List<DataLoader.Sample> trainSet = new ArrayList<>();
            for (int idx : trainIndices) trainSet.add(dataset.get(idx));

            int predL2 = KNNClassifier.predict(query, trainSet, 3, Distance.Metric.L2);
            int predL1 = KNNClassifier.predict(query, trainSet, 3, Distance.Metric.L1);
            System.out.printf("Methode %-3s -> Classe reelle : %d | Predit (k=3, L2) : %d | Predit (k=3, L1) : %d%n",
                    method.toUpperCase(), query.classId, predL2, predL1);
        }

        System.out.println("\n=== TEST ETAPE 2.b : k-MEANS (K=6 sur ART) ===");
        List<DataLoader.Sample> artData = data.get("art");
        KMeansClusterer.ClusteringResult kmRes = KMeansClusterer.fit(artData, NUM_CLASSES, 100, 42L);
        System.out.printf("Convergence en %d iterations | SSE = %.4f%n", kmRes.iterations, kmRes.sse);

        int[][] distribution = new int[NUM_CLASSES][NUM_CLASSES];
        for (int i = 0; i < artData.size(); i++) {
            distribution[kmRes.assignments[i]][artData.get(i).classId - 1]++;
        }
        System.out.println("Repartition (Lignes = Clusters 0..5, Colonnes = Classes S01..S06) :");
        for (int c = 0; c < NUM_CLASSES; c++) {
            System.out.println("Cluster " + c + " : " + Arrays.toString(distribution[c]));
        }

        System.out.println("\n=== TEST ETAPE 2.c : VOTE MAJORITAIRE (5 methodes) ===");
        int votePred = MajorityVoteClassifier.predict(queryIdx, trainIndices, data, 3, Distance.Metric.L2);
        System.out.printf("Vote majoritaire sur s01n001 -> Classe reelle : %d | Classe predite : %d%n",
                artData.get(queryIdx).classId, votePred);
    }

    /**
     * Étape 3 : évaluation supervisée (3.a, 3.b) et courbes Précision/Rappel (3.c).
     *
     * @throws IOException Si le CSV ou le PNG ne peut pas être écrit.
     */
    private void runStep3() throws IOException {
        Map<String, List<DataLoader.Sample>> data = requireData();
        showTab(TAB_CONSOLE);
        System.out.println("\n=======================================================");
        System.out.println("=== ETAPE 3.a & 3.b : EVALUATION SUPERVISEE (6 CLASSES) ===");
        System.out.println("=======================================================");

        for (String method : METHODS) {
            Evaluator.evaluateKNN_LOOCV(data.get(method), NUM_CLASSES, 3, Distance.Metric.L2)
                    .printReport("LOOCV | k-NN (k=3, L2) - Methode " + method.toUpperCase());
        }

        Evaluator.evaluateKNN_StratifiedKFold(data.get("art"), NUM_CLASSES, 4, 3, Distance.Metric.L2)
                .printReport("Stratified 4-Fold | k-NN (k=3, L2) - Methode ART");

        Evaluator.evaluateMajorityVote_LOOCV(data, NUM_CLASSES, 3, Distance.Metric.L2)
                .printReport("LOOCV | VOTE MAJORITAIRE (k=3, L2)");

        for (String method : METHODS) {
            Evaluator.evaluateKMeans(data.get(method), NUM_CLASSES, 100, 42L)
                    .printReport("k-MEANS (K=6, graine 42) - Methode " + method.toUpperCase());
        }

        System.out.println("\n=======================================================");
        System.out.println("=== ETAPE 3.c : COURBES PRECISION/RAPPEL & AUC (K=12) ===");
        System.out.println("=======================================================");

        for (String method : METHODS) {
            Evaluator.computePRCurveKNN(data.get(method), 12, Distance.Metric.L2)
                    .printSummary("k-NN " + method.toUpperCase());
        }
        Evaluator.computePRCurveMajorityVote(data, 12, Distance.Metric.L2)
                .printSummary("Vote Majoritaire");

        ExperimentRunner.exportPRCurvesCSV(PR_CSV, data, METHODS, Distance.Metric.L2);
        // false : on enregistre le PNG sans ouvrir de fenêtre, l'image est dans l'onglet
        CurvePlotter.plotPrecisionRecall(PR_CSV, false);
        refreshGraphPreviews();
    }

    /** Étape 4.a : étude paramétrique (k, distances, protocoles, k-means). */
    private void runStep4a() {
        Map<String, List<DataLoader.Sample>> data = requireData();
        showTab(TAB_CONSOLE);
        ExperimentRunner.runStep4a(data, METHODS);
    }

    /**
     * Étape 4.b : passage à l'échelle sur 6, 12 et 18 classes.
     *
     * @throws IOException Si les données ou le CSV posent problème.
     */
    private void runStep4b() throws IOException {
        requireData();
        showTab(TAB_CONSOLE);
        ExperimentRunner.runStep4b(rootSnapshot, methodFolders, METHODS, 3, Distance.Metric.L2);
        CurvePlotter.plotScaling(SCALING_CSV, false);
        refreshGraphPreviews();
    }

    /**
     * Enchaîne toutes les étapes en indiquant l'avancement dans la barre de statut.
     *
     * @throws IOException Si une étape échoue sur un fichier.
     */
    private void runAllSteps() throws IOException {
        requireData();
        setStatus("Tout exécuter : étape 1/5...");
        runStep1();
        setStatus("Tout exécuter : étape 2/5...");
        runStep2();
        setStatus("Tout exécuter : étape 3/5...");
        runStep3();
        setStatus("Tout exécuter : étape 4.a (4/5)...");
        runStep4a();
        setStatus("Tout exécuter : étape 4.b (5/5)...");
        runStep4b();
    }

    /**
     * Retrace les courbes à partir des CSV déjà présents sur le disque.
     *
     * @throws IOException Si un CSV existant ne peut pas être lu.
     */
    private void showExistingCurves() throws IOException {
        boolean pr = Files.exists(Paths.get(PR_CSV));
        boolean scaling = Files.exists(Paths.get(SCALING_CSV));
        if (pr) CurvePlotter.plotPrecisionRecall(PR_CSV, false);
        if (scaling) CurvePlotter.plotScaling(SCALING_CSV, false);

        if (!pr && !scaling) {
            System.out.println("Aucun CSV trouve : lancez d'abord les etapes 3 ou 5.");
            showTab(TAB_CONSOLE);
        } else {
            refreshGraphPreviews();
            showTab(pr ? TAB_PR : TAB_SCALING);
        }
    }

    /**
     * Teste un échantillon en leave-one-out avec les réglages choisis : prédiction
     * k-NN, prédiction du vote majoritaire, puis détail des voisins dans l'onglet
     * dédié. Les réglages sont lus ici, sur le fil Swing, avant de lancer la tâche.
     */
    private void runCustomPrediction() {
        final int queryIdx = sampleCombo.getSelectedIndex();
        final String sampleName = (String) sampleCombo.getSelectedItem();
        final String method = ((String) methodCombo.getSelectedItem()).toLowerCase();
        final int k = (Integer) kSpinner.getValue();
        final Distance.Metric metric = (Distance.Metric) metricCombo.getSelectedItem();

        executeTask("Test personnalisé", () -> {
            Map<String, List<DataLoader.Sample>> data = requireData();

            List<DataLoader.Sample> dataset = data.get(method);
            DataLoader.Sample query = dataset.get(queryIdx);

            // Apprentissage : tous les échantillons sauf celui qu'on teste
            List<DataLoader.Sample> trainSet = new ArrayList<>();
            List<Integer> trainIndices = new ArrayList<>();
            for (int i = 0; i < dataset.size(); i++) {
                if (i != queryIdx) {
                    trainSet.add(dataset.get(i));
                    trainIndices.add(i);
                }
            }

            int predKnn = KNNClassifier.predict(query, trainSet, k, metric);
            int predVote = MajorityVoteClassifier.predict(queryIdx, trainIndices, data, k, metric);

            System.out.printf("%n=== TEST PERSONNALISE (%s | k=%d | %s) ===%n", sampleName, k, metric);
            System.out.printf("Classe reelle                  : S%02d%n", query.classId);
            System.out.printf("Prediction k-NN (%-3s)          : S%02d (%s)%n",
                    method.toUpperCase(), predKnn, predKnn == query.classId ? "OK" : "Erreur");
            System.out.printf("Prediction Vote Majoritaire    : S%02d (%s)%n",
                    predVote, predVote == query.classId ? "OK" : "Erreur");

            List<KNNClassifier.Neighbor> sorted = KNNClassifier.getSortedNeighbors(query, trainSet, metric);
            showNeighbors(sampleName, query.classId, method, k, predKnn, predVote, sorted);
        });
    }

    /**
     * Remplit l'onglet « Voisins du test » et l'affiche.
     *
     * @param sampleName Le nom de l'échantillon testé.
     * @param trueClass Sa classe réelle.
     * @param method La méthode utilisée.
     * @param k Le nombre de voisins du vote.
     * @param predKnn La classe prédite par le k-NN.
     * @param predVote La classe prédite par le vote majoritaire.
     * @param sorted Les voisins triés du plus proche au plus loin.
     */
    private void showNeighbors(String sampleName, int trueClass, String method, int k,
            int predKnn, int predVote, List<KNNClassifier.Neighbor> sorted) {
        SwingUtilities.invokeLater(() -> {
            neighborQueryClass = trueClass;
            neighborK = k;
            neighborModel.setRowCount(0);
            int shown = Math.min(NEIGHBORS_SHOWN, sorted.size());
            for (int r = 0; r < shown; r++) {
                KNNClassifier.Neighbor n = sorted.get(r);
                neighborModel.addRow(new Object[] {
                        r + 1,
                        String.format("s%02dn%03d", n.sample.classId, n.sample.sampleId),
                        n.sample.classId,
                        String.format(Locale.US, "%.4f", n.distance),
                        r < k ? "oui" : ""
                });
            }
            neighborSummary.setText(String.format(
                    "%s (classe S%02d) | k-NN %s : S%02d %s | Vote : S%02d %s",
                    sampleName, trueClass, method.toUpperCase(),
                    predKnn, predKnn == trueClass ? "✓" : "✗",
                    predVote, predVote == trueClass ? "✓" : "✗"));
            tabbedPane.setSelectedIndex(TAB_NEIGHBORS);
        });
    }

    // ------------------------------------------------------------------
    // Tâches de fond, statut et redirection de la console
    // ------------------------------------------------------------------

    /** Action pouvant lever une exception, exécutée dans une tâche de fond. */
    @FunctionalInterface
    private interface ThrowingRunnable {
        /**
         * Exécute l'action.
         *
         * @throws Exception En cas d'erreur, affichée ensuite à l'utilisateur.
         */
        void run() throws Exception;
    }

    /**
     * Lance une action dans un SwingWorker pour ne pas figer l'interface. À appeler
     * depuis le fil Swing : le dossier racine y est lu une fois pour toutes, et la
     * tâche de fond n'accède plus jamais aux champs de saisie.
     *
     * @param taskName Le nom affiché dans la barre de statut.
     * @param task L'action à exécuter.
     */
    private void executeTask(String taskName, ThrowingRunnable task) {
        if (busy) return;
        busy = true;
        rootSnapshot = rootFolderField.getText().trim();
        setControlsEnabled(false);
        statusLabel.setText("En cours : " + taskName + "...");
        progressBar.setIndeterminate(true);

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                task.run();
                return null;
            }

            @Override
            protected void done() {
                busy = false;
                progressBar.setIndeterminate(false);
                setControlsEnabled(true);
                try {
                    get();
                    statusLabel.setText("Terminé : " + taskName);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    String message = describeError(cause);
                    System.err.println("\n[ERREUR] " + message);
                    statusLabel.setText("Erreur lors de : " + taskName);
                    JOptionPane.showMessageDialog(MainGUI.this,
                            message, "Erreur", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    /**
     * Rend une exception lisible pour l'utilisateur.
     *
     * @param cause L'exception levée par la tâche.
     * @return Un message en français, jamais null.
     */
    private static String describeError(Throwable cause) {
        if (cause instanceof NoSuchFileException) {
            return "Fichier introuvable : " + cause.getMessage()
                    + "\nVérifiez le dossier racine des données.";
        }
        return cause.getMessage() != null ? cause.getMessage() : cause.toString();
    }

    /**
     * Active ou désactive tous les boutons d'action.
     *
     * @param enabled Vrai pour les activer.
     */
    private void setControlsEnabled(boolean enabled) {
        for (JButton btn : actionButtons) {
            btn.setEnabled(enabled);
        }
    }

    /**
     * Change la barre de statut depuis n'importe quel fil.
     *
     * @param text Le nouveau texte.
     */
    private void setStatus(String text) {
        SwingUtilities.invokeLater(() -> statusLabel.setText(text));
    }

    /**
     * Sélectionne un onglet depuis n'importe quel fil.
     *
     * @param index L'indice de l'onglet.
     */
    private void showTab(int index) {
        SwingUtilities.invokeLater(() -> tabbedPane.setSelectedIndex(index));
    }

    /** Recharge les deux images de courbes depuis le disque (utilisable depuis tout fil). */
    private void refreshGraphPreviews() {
        SwingUtilities.invokeLater(() -> {
            updateImagePanel(prImagePanel, PR_PNG);
            updateImagePanel(scalingImagePanel, SCALING_PNG);
        });
    }

    /**
     * Charge un PNG dans un panneau d'image s'il existe.
     *
     * @param panel Le panneau à mettre à jour.
     * @param pngPath Le chemin du PNG.
     */
    private void updateImagePanel(ImagePanel panel, String pngPath) {
        File file = new File(pngPath);
        if (!file.exists()) return;
        try {
            BufferedImage img = ImageIO.read(file);
            if (img != null) panel.setImage(img);
        } catch (IOException ex) {
            System.err.println("Image illisible : " + pngPath);
        }
    }

    /** Redirige System.out et System.err vers la zone de console, en UTF-8. */
    private void redirectSystemStreams() {
        try {
            // UTF-8 explicite des deux côtés : les accents restent corrects même
            // sous Windows avec un Java antérieur à la version 18.
            PrintStream guiStream = new PrintStream(new ConsoleOutputStream(consoleArea), true, "UTF-8");
            System.setOut(guiStream);
            System.setErr(guiStream);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e); // UTF-8 existe toujours
        }
    }

    /**
     * Flux qui découpe le texte ligne par ligne et l'ajoute à une zone de texte
     * Swing, toujours depuis le fil Swing.
     */
    private static class ConsoleOutputStream extends OutputStream {
        /** La zone de texte cible. */
        private final JTextArea textArea;
        /** Octets reçus et pas encore affichés. */
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        /**
         * Construit le flux.
         *
         * @param textArea La zone de texte qui affichera la sortie.
         */
        ConsoleOutputStream(JTextArea textArea) {
            this.textArea = textArea;
        }

        @Override
        public synchronized void write(int b) {
            buffer.write(b);
            if (b == '\n') flushBuffer();
        }

        @Override
        public synchronized void write(byte[] b, int off, int len) {
            buffer.write(b, off, len);
            for (int i = off; i < off + len; i++) {
                if (b[i] == '\n') {
                    flushBuffer();
                    break;
                }
            }
        }

        @Override
        public synchronized void flush() {
            flushBuffer();
        }

        /** Envoie le contenu du tampon à la zone de texte. */
        private void flushBuffer() {
            if (buffer.size() == 0) return;
            String text = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            buffer.reset();
            SwingUtilities.invokeLater(() -> {
                textArea.append(text);
                textArea.setCaretPosition(textArea.getDocument().getLength());
            });
        }
    }

    /**
     * Point d'entrée de l'interface graphique.
     *
     * @param args Non utilisés.
     */
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Look and feel par défaut si celui du système est indisponible
        }
        SwingUtilities.invokeLater(() -> new MainGUI().setVisible(true));
    }
}
