package src;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

public class MaxFlowVisualizer extends JFrame {

    enum EditMode { OFF, ADD_NODE, ADD_EDGE, SET_SOURCE, SET_SINK, DELETE }
    EditMode editMode = EditMode.OFF;
    Node selectedNode = null; // For edge drawing state

    static class Node {
        int id;
        String name;
        int x, y;

        public Node(int id, String name, int x, int y) {
            this.id = id;
            this.name = name;
            this.x = x;
            this.y = y;
        }
    }

    static class Edge {
        Node from, to;
        int capacity;
        int flow;
        Edge residual;

        public Edge(Node from, Node to, int capacity) {
            this.from = from;
            this.to = to;
            this.capacity = capacity;
            this.flow = 0;
        }

        int residualCapacity() {
            return capacity - flow;
        }

        void pushFlow(int f) {
            flow += f;
            residual.flow -= f; // negative flow on residual implies reverse capacity
        }

        boolean isBackwardElement() {
            return capacity == 0;
        }
    }

    static class FlowNetwork {
        Map<Integer, Node> nodes = new LinkedHashMap<>();
        Map<Integer, List<Edge>> adj = new LinkedHashMap<>();
        Node source;
        Node sink;
        int nextNodeId = 0;

        Node addNode(String name, int x, int y) {
            Node n = new Node(nextNodeId++, name, x, y);
            nodes.put(n.id, n);
            adj.put(n.id, new ArrayList<>());
            return n;
        }

        void removeNode(Node n) {
            if (n == source) source = null;
            if (n == sink) sink = null;
            nodes.remove(n.id);
            adj.remove(n.id);
            for (List<Edge> edges : adj.values()) {
                edges.removeIf(e -> e.to == n);
            }
        }

        void addEdge(Node from, Node to, int capacity) {
            removeEdge(from, to);

            Edge forward = new Edge(from, to, capacity);
            Edge backward = new Edge(to, from, 0);
            forward.residual = backward;
            backward.residual = forward;

            adj.get(from.id).add(forward);
            adj.get(to.id).add(backward);
        }

        void removeEdge(Node from, Node to) {
            List<Edge> fromEdges = adj.get(from.id);
            if (fromEdges != null) {
                fromEdges.removeIf(e -> e.to == to);
            }
            List<Edge> toEdges = adj.get(to.id);
            if (toEdges != null) {
                toEdges.removeIf(e -> e.to == from);
            }
        }

        void clearFlows() {
            for (List<Edge> edges : adj.values()) {
                for (Edge e : edges) {
                    e.flow = 0;
                }
            }
        }

        Edge getEdge(Node from, Node to) {
            List<Edge> fromEdges = adj.get(from.id);
            if (fromEdges == null) return null;
            for (Edge e : fromEdges) {
                if (e.to == to) return e;
            }
            return null;
        }

        Node getNodeAt(int mx, int my) {
            for (Node n : nodes.values()) {
                if (Math.hypot(n.x - mx, n.y - my) <= MaxFlowVisualizer.R) {
                    return n;
                }
            }
            return null;
        }

        Edge getEdgeAt(int mx, int my) {
            for (List<Edge> edges : adj.values()) {
                for (Edge e : edges) {
                    if (e.isBackwardElement()) continue;
                    double dist = Line2D.ptSegDist(e.from.x, e.from.y, e.to.x, e.to.y, mx, my);
                    if (dist < 8) return e;
                }
            }
            return null;
        }
        
        FlowNetwork cloneNetwork() {
            FlowNetwork clone = new FlowNetwork();
            clone.nextNodeId = this.nextNodeId;
            for (Node n : this.nodes.values()) {
                Node cn = new Node(n.id, n.name, n.x, n.y);
                clone.nodes.put(cn.id, cn);
                clone.adj.put(cn.id, new ArrayList<>());
                if (this.source == n) clone.source = cn;
                if (this.sink == n) clone.sink = cn;
            }
            for (List<Edge> edges : this.adj.values()) {
                for (Edge e : edges) {
                    if (!e.isBackwardElement()) {
                        Node u = clone.nodes.get(e.from.id);
                        Node v = clone.nodes.get(e.to.id);
                        clone.addEdge(u, v, e.capacity);
                    }
                }
            }
            return clone;
        }
    }

    static final int R = 27; // node radius

    FlowNetwork sampleNetwork;
    FlowNetwork customNetwork;
    FlowNetwork currentNetwork;

    final List<List<Edge>> allPaths = new ArrayList<>();
    final List<Integer> pathFlows = new ArrayList<>();
    final List<String> traceLog = new ArrayList<>();

    int totalFlow = 0;
    int stepNum = 0;
    boolean done = false;
    List<Edge> currentPath = null;

    GraphPanel graphPanel;
    JTextArea traceArea, residualArea, flowArea;
    JLabel lblFlow, lblStep;
    JButton btnReset, btnStep, btnRunAll;
    JCheckBox chkShowBackward;
    JPanel editTools;

    public MaxFlowVisualizer() {
        super("Ford-Fulkerson Max Flow  —  City Water Distribution Network  (Dynamic Graph)");
        initGraphs();
        buildUI();
        resetAll();
        setSize(1180, 720);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    void initGraphs() {
        sampleNetwork = new FlowNetwork();
        Node n0 = sampleNetwork.addNode("S", 70, 210);
        Node n1 = sampleNetwork.addNode("C1", 220, 75);
        Node n2 = sampleNetwork.addNode("C2", 295, 210);
        Node n3 = sampleNetwork.addNode("C3", 445, 75);
        Node n4 = sampleNetwork.addNode("C4", 295, 345);
        Node n5 = sampleNetwork.addNode("C5", 445, 210);
        Node n6 = sampleNetwork.addNode("C6", 445, 345);
        Node n7 = sampleNetwork.addNode("T", 600, 210);

        sampleNetwork.source = n0;
        sampleNetwork.sink = n7;

        sampleNetwork.addEdge(n0, n1, 12);
        sampleNetwork.addEdge(n0, n2, 8);
        sampleNetwork.addEdge(n0, n4, 15);
        sampleNetwork.addEdge(n1, n3, 9);
        sampleNetwork.addEdge(n1, n5, 6);
        sampleNetwork.addEdge(n2, n3, 7);
        sampleNetwork.addEdge(n2, n4, 5);
        sampleNetwork.addEdge(n2, n5, 10);
        sampleNetwork.addEdge(n3, n7, 11);
        sampleNetwork.addEdge(n4, n6, 18);
        sampleNetwork.addEdge(n2, n6, 5);
        sampleNetwork.addEdge(n5, n7, 14);
        sampleNetwork.addEdge(n6, n7, 9);

        currentNetwork = sampleNetwork;
    }

    void resetAll() {
        currentNetwork.clearFlows();
        
        allPaths.clear();
        pathFlows.clear();
        traceLog.clear();
        totalFlow = 0;
        stepNum = 0;
        done = false;
        currentPath = null;
        selectedNode = null;

        traceLog.add("╔══════════════════════════════════════════╗");
        traceLog.add("║  Ford-Fulkerson Algorithm (Based on CLRS)║");
        traceLog.add("╚══════════════════════════════════════════╝");
        traceLog.add("");
        if (currentNetwork.source != null && currentNetwork.sink != null) {
            traceLog.add("  Source : " + currentNetwork.source.name + "    Sink : " + currentNetwork.sink.name);
        } else {
            traceLog.add("  [!] WARNING: Source or Sink is not set. Execution cannot begin.");
        }
        traceLog.add("");
        traceLog.add("  Original pipe capacities (ML/day):");
        
        List<Node> nodesInfo = new ArrayList<>(currentNetwork.nodes.values());
        for (Node u : nodesInfo) {
            List<Edge> edges = currentNetwork.adj.get(u.id);
            if (edges != null) {
                for (Edge e : edges) {
                    if (!e.isBackwardElement()) {
                        traceLog.add(String.format("    %2s → %2s  :  %d", u.name, e.to.name, e.capacity));
                    }
                }
            }
        }
        traceLog.add("");
        traceLog.add("  ▶ Press 'Step' to advance one augmentation,");
        traceLog.add("    or 'Run All' to execute the full algorithm.");
        traceLog.add("  ── Backward edges shown as dashed curved arrows.");
        traceLog.add("");
        updateUI();
    }

    List<Edge> bfs() {
        if (currentNetwork.source == null || currentNetwork.sink == null) return null;

        Map<Node, Edge> edgeTo = new HashMap<>();
        Deque<Node> queue = new ArrayDeque<>();
        
        queue.add(currentNetwork.source);
        edgeTo.put(currentNetwork.source, null);

        while (!queue.isEmpty()) {
            Node u = queue.poll();
            List<Edge> edges = new ArrayList<>(currentNetwork.adj.get(u.id));
            edges.sort((a, b) -> b.residualCapacity() - a.residualCapacity());

            for (Edge e : edges) {
                Node v = e.to;
                if (!edgeTo.containsKey(v) && e.residualCapacity() > 0) {
                    edgeTo.put(v, e);
                    if (v == currentNetwork.sink) {
                        LinkedList<Edge> path = new LinkedList<>();
                        Node curr = currentNetwork.sink;
                        while (curr != currentNetwork.source) {
                            Edge p = edgeTo.get(curr);
                            path.addFirst(p);
                            curr = p.from;
                        }
                        return path;
                    }
                    queue.add(v);
                }
            }
        }
        return null;
    }

    boolean ffStep() {
        if (done) return false;
        
        if (currentNetwork.source == null || currentNetwork.sink == null) {
             JOptionPane.showMessageDialog(this, "Please set both Source and Sink nodes before running.");
             return false;
        }

        List<Edge> path = bfs();

        if (path == null) {
            done = true;
            currentPath = null;
            traceLog.add("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
            traceLog.add("  No more augmenting paths in residual Gf.");
            traceLog.add("  Ford-Fulkerson COMPLETE.");
            traceLog.add("");
            traceLog.add("  ► MAXIMUM FLOW = " + totalFlow + " million litres/day");
            traceLog.add("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
            return false;
        }

        int cf = Integer.MAX_VALUE;
        for (Edge e : path) {
            cf = Math.min(cf, e.residualCapacity());
        }

        for (Edge e : path) {
            e.pushFlow(cf);
        }
        
        totalFlow += cf;
        stepNum++;
        allPaths.add(new ArrayList<>(path));
        pathFlows.add(cf);
        currentPath = path;

        StringBuilder ps = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            if (i > 0) ps.append(" → ");
            if (i == 0) ps.append(path.get(0).from.name).append(" → ");
            ps.append(path.get(i).to.name);
        }
        traceLog.add("┌─────────────────────────────────────────");
        traceLog.add(String.format("│  Step %d", stepNum));
        traceLog.add(String.format("│  Augmenting Path : %s", ps));
        traceLog.add(String.format("│  Bottleneck cf(p): %d ML/day", cf));
        traceLog.add("│  Edge details after augmentation:");
        for (Edge e : path) {
            if (!e.isBackwardElement()) {
                traceLog.add(String.format(
                        "│    [FWD] %s→%s  flow=%d/%d  residual=%d",
                        e.from.name, e.to.name, e.flow, e.capacity, e.residualCapacity()));
            } else {
                traceLog.add(String.format(
                        "│    [BWD] %s→%s [backward — cancels %d on %s→%s, new flow=%d/%d]",
                        e.from.name, e.to.name, cf, e.to.name, e.from.name,
                        e.residual.flow, e.residual.capacity));
            }
        }
        traceLog.add(String.format("│  Cumulative Flow  : %d ML/day", totalFlow));
        traceLog.add("└─────────────────────────────────────────");
        traceLog.add("");
        return true;
    }

    void runAll() {
        resetAll();
        while (ffStep()) { /* keep augmenting */ }
        updateUI();
    }

    void buildUI() {
        setLayout(new BorderLayout(4, 4));

        JPanel headerPanel = new JPanel(new BorderLayout());
        JLabel title = new JLabel(
                "City Water Distribution  —  Ford-Fulkerson Maximum Flow  (Dynamic Graph)",
                SwingConstants.CENTER);
        title.setFont(new Font("Arial", Font.BOLD, 15));
        title.setForeground(new Color(25, 55, 120));
        title.setBorder(new EmptyBorder(8, 0, 4, 0));
        headerPanel.add(title, BorderLayout.NORTH);

        JPanel topToolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        String[] modes = {"Sample Graph (Read-Only)", "Custom Graph (Editable)"};
        JComboBox<String> cbMode = new JComboBox<>(modes);
        topToolbar.add(new JLabel(" Mode: "));
        topToolbar.add(cbMode);
        topToolbar.add(Box.createHorizontalStrut(10));
        
        JToggleButton tBtnAddNode = new JToggleButton("Add Node");
        JToggleButton tBtnAddEdge = new JToggleButton("Add/Update Edge");
        JToggleButton tBtnSource = new JToggleButton("Set Source");
        JToggleButton tBtnSink = new JToggleButton("Set Sink");
        JToggleButton tBtnDelete = new JToggleButton("Delete");

        ButtonGroup bg = new ButtonGroup();
        bg.add(tBtnAddNode); bg.add(tBtnAddEdge); bg.add(tBtnSource); bg.add(tBtnSink); bg.add(tBtnDelete);

        editTools = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        editTools.add(tBtnAddNode);
        editTools.add(tBtnAddEdge);
        editTools.add(tBtnSource);
        editTools.add(tBtnSink);
        editTools.add(tBtnDelete);
        editTools.setVisible(false);
        topToolbar.add(editTools);

        headerPanel.add(topToolbar, BorderLayout.SOUTH);
        add(headerPanel, BorderLayout.NORTH);

        graphPanel = new GraphPanel();
        graphPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEtchedBorder(), " Flow Network Visualisation "));
        graphPanel.setPreferredSize(new Dimension(700, 450));

        traceArea = makeTA();
        residualArea = makeTA();
        flowArea = makeTA();

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("📋  Execution Trace", new JScrollPane(traceArea));
        tabs.addTab("🔁  Residual Graph", new JScrollPane(residualArea));
        tabs.addTab("💧  Edge Flow Table", new JScrollPane(flowArea));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, graphPanel, tabs);
        split.setDividerLocation(700);
        split.setResizeWeight(0.60);
        add(split, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 7));
        bottom.setBorder(new EmptyBorder(2, 6, 6, 6));

        btnReset = styledButton("↺  Reset", new Color(170, 50, 50));
        btnStep = styledButton("▶  Step", new Color(50, 110, 200));
        btnRunAll = styledButton("▶▶ Run All", new Color(30, 140, 60));

        chkShowBackward = new JCheckBox("Always Show Backward Edges");
        chkShowBackward.setFont(new Font("Arial", Font.PLAIN, 12));
        chkShowBackward.setSelected(false);
        chkShowBackward.addActionListener(e -> graphPanel.repaint());

        lblStep = new JLabel("Step: 0");
        lblStep.setFont(new Font("Arial", Font.PLAIN, 13));

        lblFlow = new JLabel("Max Flow:  —");
        lblFlow.setFont(new Font("Arial", Font.BOLD, 14));
        lblFlow.setForeground(new Color(0, 105, 0));

        btnReset.addActionListener(e -> resetAll());
        btnStep.addActionListener(e -> {
            ffStep();
            updateUI();
        });
        btnRunAll.addActionListener(e -> runAll());

        bottom.add(btnReset);
        bottom.add(btnStep);
        bottom.add(btnRunAll);
        bottom.add(makeSep());
        bottom.add(chkShowBackward);
        bottom.add(makeSep());
        bottom.add(lblStep);
        bottom.add(Box.createHorizontalStrut(22));
        bottom.add(lblFlow);
        add(bottom, BorderLayout.SOUTH);

        // Interactive Graph Logic
        cbMode.addActionListener(e -> {
            if (cbMode.getSelectedIndex() == 0) {
                currentNetwork = sampleNetwork;
                editMode = EditMode.OFF;
                editTools.setVisible(false);
                bg.clearSelection();
            } else {
                if (customNetwork == null) {
                    customNetwork = sampleNetwork.cloneNetwork();
                }
                currentNetwork = customNetwork;
                tBtnAddNode.setSelected(true);
                editMode = EditMode.ADD_NODE;
                editTools.setVisible(true);
            }
            resetAll();
        });

        ActionListener modeAction = e -> {
            if (tBtnAddNode.isSelected()) editMode = EditMode.ADD_NODE;
            else if (tBtnAddEdge.isSelected()) editMode = EditMode.ADD_EDGE;
            else if (tBtnSource.isSelected()) editMode = EditMode.SET_SOURCE;
            else if (tBtnSink.isSelected()) editMode = EditMode.SET_SINK;
            else if (tBtnDelete.isSelected()) editMode = EditMode.DELETE;
            selectedNode = null;
            graphPanel.repaint();
        };

        tBtnAddNode.addActionListener(modeAction);
        tBtnAddEdge.addActionListener(modeAction);
        tBtnSource.addActionListener(modeAction);
        tBtnSink.addActionListener(modeAction);
        tBtnDelete.addActionListener(modeAction);

        graphPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (editMode == EditMode.OFF) return;
                
                int mx = e.getX(), my = e.getY();
                Node clickedNode = currentNetwork.getNodeAt(mx, my);
                Edge clickedEdge = currentNetwork.getEdgeAt(mx, my);
                
                if (editMode == EditMode.ADD_NODE) {
                    if (clickedNode == null) {
                        String name = JOptionPane.showInputDialog(MaxFlowVisualizer.this, "Node Name:");
                        if (name != null && !name.trim().isEmpty()) {
                            currentNetwork.addNode(name.trim(), mx, my);
                            resetAll(); // ensure logic rests
                        }
                    }
                } else if (editMode == EditMode.ADD_EDGE) {
                    if (clickedNode != null) {
                        if (selectedNode == null) {
                            selectedNode = clickedNode;
                        } else {
                            if (clickedNode != selectedNode) {
                                String capStr = JOptionPane.showInputDialog(MaxFlowVisualizer.this, "Capacity (integer):");
                                if (capStr != null) {
                                    try {
                                        int cap = Integer.parseInt(capStr);
                                        if (cap > 0) {
                                            currentNetwork.addEdge(selectedNode, clickedNode, cap);
                                        } else {
                                            JOptionPane.showMessageDialog(MaxFlowVisualizer.this, "Capacity must be positive");
                                        }
                                    } catch (NumberFormatException ex) {
                                        JOptionPane.showMessageDialog(MaxFlowVisualizer.this, "Invalid capacity");
                                    }
                                }
                                selectedNode = null;
                                resetAll();
                            }
                        }
                    } else {
                        selectedNode = null; // click empty space clears selection
                    }
                } else if (editMode == EditMode.SET_SOURCE) {
                    if (clickedNode != null) {
                        currentNetwork.source = clickedNode;
                        resetAll();
                    }
                } else if (editMode == EditMode.SET_SINK) {
                    if (clickedNode != null) {
                        currentNetwork.sink = clickedNode;
                        resetAll();
                    }
                } else if (editMode == EditMode.DELETE) {
                    if (clickedNode != null) {
                        currentNetwork.removeNode(clickedNode);
                        resetAll();
                    } else if (clickedEdge != null) {
                        currentNetwork.removeEdge(clickedEdge.from, clickedEdge.to);
                        resetAll();
                    }
                }
                graphPanel.repaint();
            }
        });

        graphPanel.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                if (editMode == EditMode.ADD_EDGE && selectedNode != null) {
                    graphPanel.mouseCurrentX = e.getX();
                    graphPanel.mouseCurrentY = e.getY();
                    graphPanel.repaint();
                }
            }
        });
    }

    static JTextArea makeTA() {
        JTextArea ta = new JTextArea();
        ta.setFont(new Font("Monospaced", Font.PLAIN, 12));
        ta.setEditable(false);
        ta.setMargin(new Insets(4, 6, 4, 6));
        return ta;
    }

    static JButton styledButton(String text, Color bg) {
        JButton b = new JButton(text);
        b.setBackground(bg);
        b.setForeground(Color.WHITE);
        b.setFont(new Font("Arial", Font.BOLD, 13));
        b.setFocusPainted(false);
        b.setOpaque(true);
        b.setBorderPainted(false);
        return b;
    }

    static JSeparator makeSep() {
        JSeparator s = new JSeparator(SwingConstants.VERTICAL);
        s.setPreferredSize(new Dimension(2, 28));
        return s;
    }

    void updateUI() {
        StringBuilder sb = new StringBuilder();
        for (String line : traceLog) {
            sb.append(line).append('\n');
        }
        traceArea.setText(sb.toString());
        traceArea.setCaretPosition(traceArea.getDocument().getLength());

        List<Node> activeNodes = new ArrayList<>(currentNetwork.nodes.values());
        activeNodes.sort(Comparator.comparingInt(a -> a.id));

        sb.setLength(0);
        sb.append("Residual-capacity matrix  cf[u][v]  (CLRS §26.1)\n");
        sb.append("('.'' means 0 / no residual capacity)\n\n");
        sb.append(String.format("%-6s", ""));
        for (Node n : activeNodes) sb.append(String.format("%-7s", n.name));
        sb.append('\n').append("─".repeat(60)).append('\n');
        
        for (Node u : activeNodes) {
            sb.append(String.format("%-6s", u.name));
            for (Node v : activeNodes) {
                Edge e = currentNetwork.getEdge(u, v);
                if (e != null && e.residualCapacity() > 0) {
                    sb.append(String.format("%-7d", e.residualCapacity()));
                } else {
                    sb.append(String.format("%-7s", "."));
                }
            }
            sb.append('\n');
        }

        sb.append("\nBackward (Reverse) Residual Edges:\n");
        sb.append("─".repeat(55)).append('\n');
        boolean anyBackward = false;
        for (Node u : activeNodes) {
            List<Edge> edges = currentNetwork.adj.get(u.id);
            if (edges != null) {
                for (Edge e : edges) {
                    if (e.isBackwardElement() && e.residualCapacity() > 0) {
                        sb.append(String.format("  %s→%s (backward): residual=%d  (flow on %s→%s = %d/%d)\n",
                                e.from.name, e.to.name, e.residualCapacity(),
                                e.to.name, e.from.name, e.residual.flow, e.residual.capacity));
                        anyBackward = true;
                    }
                }
            }
        }
        if (!anyBackward) sb.append("  (none yet)\n");
        residualArea.setText(sb.toString());

        sb.setLength(0);
        sb.append(String.format("Edge Flow Table  (after step %d)\n\n", stepNum));
        sb.append(String.format("%-6s  %-6s  %8s  %6s  %8s  %10s\n", "From", "To", "Flow", "Cap", "Residual", "Direction"));
        sb.append("─".repeat(60)).append('\n');
        for (Node u : activeNodes) {
            List<Edge> edges = currentNetwork.adj.get(u.id);
            if (edges != null) {
                for (Edge e : edges) {
                    if (!e.isBackwardElement()) {
                        sb.append(String.format("%-6s  %-6s  %8d  %6d  %8d  %s\n",
                                e.from.name, e.to.name, e.flow, e.capacity, e.residualCapacity(), "→ Forward"));
                    }
                }
            }
        }

        if (!allPaths.isEmpty()) {
            sb.append("\n\nAugmenting Paths Found So Far:\n");
            sb.append("─".repeat(55)).append('\n');
            for (int i = 0; i < allPaths.size(); i++) {
                StringBuilder ps = new StringBuilder();
                List<Edge> p = allPaths.get(i);
                ps.append(p.get(0).from.name);
                for (Edge e : p) {
                    ps.append("→").append(e.to.name);
                }
                sb.append(String.format("  Path %d : %-40s  cf=%d\n", i + 1, ps, pathFlows.get(i)));
            }
        }

        if (done) {
            sb.append("\n").append("═".repeat(55)).append('\n');
            sb.append(String.format("  MAXIMUM FLOW = %d ML/day\n", totalFlow));
            sb.append("═".repeat(55)).append('\n');
        }
        flowArea.setText(sb.toString());

        lblStep.setText("Step: " + stepNum);
        if (done) {
            lblFlow.setText("Max Flow:  " + totalFlow + "  ML/day");
            lblFlow.setForeground(new Color(0, 130, 0));
        } else if (totalFlow > 0) {
            lblFlow.setText("Flow so far:  " + totalFlow + "  ML/day");
            lblFlow.setForeground(new Color(50, 100, 200));
        } else {
            lblFlow.setText("Max Flow:  —");
            lblFlow.setForeground(new Color(100, 100, 100));
        }
        btnStep.setEnabled(!done && currentNetwork.source != null && currentNetwork.sink != null);
        btnRunAll.setEnabled(!done && currentNetwork.source != null && currentNetwork.sink != null);

        graphPanel.repaint();
    }

    class GraphPanel extends JPanel {
        final Color BG_PANEL = new Color(245, 248, 255);
        final Color C_NODE = new Color(235, 115, 25);
        final Color C_SOURCE = new Color(160, 40, 30);
        final Color C_SINK = new Color(20, 120, 30);
        final Color C_HL_NODE = new Color(30, 190, 60);
        final Color C_EDGE = new Color(70, 70, 90);
        final Color C_HL_EDGE = new Color(0, 180, 40);
        final Color C_HL_BWD = new Color(200, 80, 200);
        final Color C_FLOW_EDGE = new Color(20, 90, 220);
        final Color C_BWD_EDGE = new Color(180, 60, 180);

        final float[] DASH = { 6f, 4f };
        int mouseCurrentX = 0, mouseCurrentY = 0;

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            g2.setColor(BG_PANEL);
            g2.fillRect(0, 0, getWidth(), getHeight());

            Set<Edge> hlEdges = new HashSet<>();
            Set<Node> hlNodes = new HashSet<>();
            if (currentPath != null) {
                hlEdges.addAll(currentPath);
                for (Edge e : currentPath) {
                    hlNodes.add(e.from);
                    hlNodes.add(e.to);
                }
            }

            drawAllEdges(g2, hlEdges);
            
            if (editMode == EditMode.ADD_EDGE && selectedNode != null) {
                g2.setColor(new Color(150, 150, 150));
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, DASH, 0f));
                g2.drawLine(selectedNode.x, selectedNode.y, mouseCurrentX, mouseCurrentY);
            }
            
            drawAllNodes(g2, hlNodes);
            drawLegend(g2);
            if (currentPath != null) drawCurrentPathBanner(g2);
        }

        void drawAllEdges(Graphics2D g2, Set<Edge> hlEdges) {
            for (List<Edge> edges : currentNetwork.adj.values()) {
                for (Edge e : edges) {
                    if (e.isBackwardElement()) continue;

                    boolean hl = hlEdges.contains(e);
                    int flow = e.flow;
                    boolean used = (flow > 0) && done;

                    Color edgeCol = hl ? C_HL_EDGE : (used ? C_FLOW_EDGE : C_EDGE);
                    float sw = hl ? 3.6f : (used ? 2.6f : 1.8f);

                    drawForwardEdge(g2, e, edgeCol, sw, flow);
                }
            }

            boolean showAll = chkShowBackward.isSelected();
            for (List<Edge> edges : currentNetwork.adj.values()) {
                for (Edge e : edges) {
                    if (!e.isBackwardElement() || e.residualCapacity() <= 0) continue;

                    boolean hlBwd = hlEdges.contains(e);
                    if (!hlBwd && !showAll && !done) continue;

                    Color edgeCol = hlBwd ? C_HL_BWD : C_BWD_EDGE;
                    float sw = hlBwd ? 3.2f : 1.8f;

                    drawBackwardEdge(g2, e, edgeCol, sw);
                }
            }
        }

        void drawForwardEdge(Graphics2D g2, Edge e, Color edgeCol, float sw, int flow) {
            double dx = e.to.x - e.from.x;
            double dy = e.to.y - e.from.y;
            double len = Math.hypot(dx, dy);
            if (len == 0) return;
            double ux = dx / len, uy = dy / len;

            double perpX = -uy * 6, perpY = ux * 6;

            int x1 = (int) (e.from.x + ux * R + perpX);
            int y1 = (int) (e.from.y + uy * R + perpY);
            int x2 = (int) (e.to.x - ux * R + perpX);
            int y2 = (int) (e.to.y - uy * R + perpY);

            g2.setColor(edgeCol);
            g2.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(x1, y1, x2, y2);
            fillArrowHead(g2, x1, y1, x2, y2, edgeCol);

            String lbl;
            if (done) lbl = String.valueOf(e.residualCapacity());
            else if (stepNum > 0) lbl = String.format("%d/%d", flow, e.capacity);
            else lbl = String.valueOf(e.capacity);

            int mx = (int) ((e.from.x + e.to.x) / 2.0 + perpX - uy * 16);
            int my = (int) ((e.from.y + e.to.y) / 2.0 + perpY + ux * 16);
            drawEdgeLabel(g2, lbl, mx, my, edgeCol);
        }

        void drawBackwardEdge(Graphics2D g2, Edge e, Color edgeCol, float sw) {
            double dx = e.to.x - e.from.x;
            double dy = e.to.y - e.from.y;
            double len = Math.hypot(dx, dy);
            if (len == 0) return;
            double ux = dx / len, uy = dy / len;

            double perpX = -uy * 8, perpY = ux * 8;

            int x1 = (int) (e.from.x + ux * R + perpX);
            int y1 = (int) (e.from.y + uy * R + perpY);
            int x2 = (int) (e.to.x - ux * R + perpX);
            int y2 = (int) (e.to.y - uy * R + perpY);

            g2.setColor(edgeCol);
            g2.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(x1, y1, x2, y2);
            fillArrowHead(g2, x1, y1, x2, y2, edgeCol);

            String lbl = String.valueOf(e.residualCapacity());
            int mx = (int) ((e.from.x + e.to.x) / 2.0 + perpX - uy * 14);
            int my = (int) ((e.from.y + e.to.y) / 2.0 + perpY + ux * 14);
            drawEdgeLabel(g2, lbl, mx, my, edgeCol);
        }

        void fillArrowHead(Graphics2D g2, int x1, int y1, int x2, int y2, Color c) {
            double angle = Math.atan2(y2 - y1, x2 - x1);
            int sz = 11;
            int[] xs = { x2, (int) (x2 - sz * Math.cos(angle - 0.42)), (int) (x2 - sz * Math.cos(angle + 0.42)) };
            int[] ys = { y2, (int) (y2 - sz * Math.sin(angle - 0.42)), (int) (y2 - sz * Math.sin(angle + 0.42)) };
            g2.setColor(c);
            g2.fillPolygon(xs, ys, 3);
        }

        void drawEdgeLabel(Graphics2D g2, String text, int cx, int cy, Color textCol) {
            g2.setFont(new Font("Arial", Font.BOLD, 11));
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(text);
            int th = fm.getAscent();
            g2.setColor(new Color(255, 255, 255, 215));
            g2.fillRoundRect(cx - tw / 2 - 3, cy - th, tw + 6, th + 4, 5, 5);
            g2.setColor(textCol);
            g2.drawString(text, cx - tw / 2, cy);
        }

        void drawAllNodes(Graphics2D g2, Set<Node> hlNodes) {
            for (Node n : currentNetwork.nodes.values()) {
                boolean hl = hlNodes.contains(n) || n == selectedNode;
                g2.setColor(new Color(0, 0, 0, 40));
                g2.fillOval(n.x - R + 3, n.y - R + 3, R * 2, R * 2);

                Color fill = hl ? C_HL_NODE : (n == currentNetwork.source ? C_SOURCE : (n == currentNetwork.sink ? C_SINK : C_NODE));
                g2.setColor(fill);
                g2.fillOval(n.x - R, n.y - R, R * 2, R * 2);

                GradientPaint gloss = new GradientPaint(n.x - R, n.y - R, new Color(255, 255, 255, 90), n.x - R, n.y, new Color(255, 255, 255, 0));
                g2.setPaint(gloss);
                g2.fillOval(n.x - R, n.y - R, R * 2, R * 2);

                g2.setColor(fill.darker().darker());
                g2.setStroke(new BasicStroke(hl ? 3f : 2.3f));
                g2.drawOval(n.x - R, n.y - R, R * 2, R * 2);

                g2.setColor(Color.WHITE);
                g2.setFont(new Font("Arial", Font.BOLD, 13));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(n.name, n.x - fm.stringWidth(n.name) / 2, n.y + fm.getAscent() / 2 - 1);
                
                // Overlay 'S' or 'T' if source/sink to be clear
                if (n == currentNetwork.source) {
                    g2.setFont(new Font("Arial", Font.BOLD, 10));
                    g2.setColor(Color.BLACK);
                    g2.drawString("[START]", n.x - 20, n.y - R - 2);
                } else if (n == currentNetwork.sink) {
                    g2.setFont(new Font("Arial", Font.BOLD, 10));
                    g2.setColor(Color.BLACK);
                    g2.drawString("[END]", n.x - 15, n.y - R - 2);
                }
            }
        }

        void drawLegend(Graphics2D g2) {
            int lx = 8, ly = getHeight() - 138;
            g2.setColor(new Color(245, 248, 255, 230));
            g2.fillRoundRect(lx - 4, ly - 16, 240, 132, 10, 10);
            g2.setColor(Color.GRAY);
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(lx - 4, ly - 16, 240, 132, 10, 10);

            g2.setFont(new Font("Arial", Font.BOLD, 10));
            g2.setColor(new Color(55, 55, 55));
            g2.drawString("LEGEND", lx, ly - 3);
            ly += 12;
            legendLine(g2, lx, ly, C_EDGE, false, "Edge (capacity / flow/cap)");
            ly += 18;
            legendLine(g2, lx, ly, C_HL_EDGE, false, "Forward path (augmenting)");
            ly += 18;
            legendLine(g2, lx, ly, C_FLOW_EDGE, false, "Forward edge with flow [f/c]");
            ly += 18;
            legendLine(g2, lx, ly, C_BWD_EDGE, false, "Backward residual edge");
            ly += 18;
            legendLine(g2, lx, ly, C_HL_BWD, false, "Backward edge (in path)");
            ly += 18;
            g2.setColor(C_HL_NODE);
            g2.fillOval(lx, ly - 9, 13, 13);
            g2.setColor(new Color(55, 55, 55));
            g2.setFont(new Font("Arial", Font.PLAIN, 10));
            g2.drawString("Path node (highlighted)", lx + 18, ly);
        }

        void legendLine(Graphics2D g2, int lx, int ly, Color c, boolean dashed, String label) {
            g2.setColor(c);
            g2.setStroke(new BasicStroke(dashed ? 2f : 2.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, DASH, 0f));
            g2.drawLine(lx, ly, lx + 22, ly);
            g2.setStroke(new BasicStroke(2f));
            g2.fillPolygon(new int[] { lx + 22, lx + 16, lx + 16 }, new int[] { ly, ly - 3, ly + 3 }, 3);
            g2.setColor(new Color(55, 55, 55));
            g2.setFont(new Font("Arial", Font.PLAIN, 10));
            g2.drawString(label, lx + 28, ly + 4);
        }

        void drawCurrentPathBanner(Graphics2D g2) {
            if (currentPath == null || currentPath.isEmpty()) return;
            StringBuilder ps = new StringBuilder("Path: ");
            ps.append(currentPath.get(0).from.name);
            for (Edge e : currentPath) {
                ps.append(e.isBackwardElement() ? " ←[bwd] " : " → ").append(e.to.name);
            }
            if (!pathFlows.isEmpty()) ps.append(String.format("   [cf = %d ML/day]", pathFlows.get(pathFlows.size() - 1)));

            g2.setFont(new Font("Arial", Font.BOLD, 12));
            FontMetrics fm = g2.getFontMetrics();
            int sw = fm.stringWidth(ps.toString());
            int bx = (getWidth() - sw) / 2;
            int by = getHeight() - 14;

            g2.setColor(new Color(0, 100, 0, 210));
            g2.fillRoundRect(bx - 8, by - fm.getAscent() - 2, sw + 16, fm.getHeight() + 4, 8, 8);
            g2.setColor(Color.WHITE);
            g2.drawString(ps.toString(), bx, by);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
            new MaxFlowVisualizer().setVisible(true);
        });
    }
}