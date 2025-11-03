package com.issbr.logsim.ui;

import com.issbr.logsim.core.*;
import com.issbr.logsim.gates.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class ChipIO {

    private static final java.util.Set<String> PRIMITIVES = java.util.Set.of(
            "AND","NAND","OR","NOR","XOR","OR3","OR4","NOT","SW","LAMP","7SEG"
    );



    private ChipIO() {}

    private static boolean chipExists(String name) {
        try { return java.nio.file.Files.exists(chipsDir().resolve(name + ".json")); }
        catch (Exception e) { return false; }
    }

    /* ====== Files ====== */
    public static Path chipsDir() throws IOException {
        Path dir = Paths.get(System.getProperty("user.home"), ".dlsim", "chips");
        Files.createDirectories(dir);
        return dir;
    }
    public static List<String> listChips() {
        try (var s = Files.list(chipsDir())) {
            return s.filter(p -> p.getFileName().toString().endsWith(".json"))
                    .map(p -> p.getFileName().toString().replace(".json",""))
                    .sorted()
                    .toList();
        } catch (IOException e) { return List.of(); }
    }

    /* ====== DTOs (NEW schema) ====== */
    public static final class NodeDto {
        public String id;      // "n1", "n2", ...
        public String type;    // AND, OR, ...
        public String name;    // UI name
        public double x, y;    // layout
    }
    public static final class EpDto {
        public String node;    // node id
        public String side;    // "IN" or "OUT"
        public int index;      // pin index within that side
    }
    public static final class WireDtoV2 {
        public EpDto from, to; // explicit endpoints
    }

    // (Old schema support)
    public static final class WireDtoV1 {
        public String fromNode, fromPin, toNode, toPin;
    }

    public static final class ModelDto {
        public String chipName;
        public List<NodeDto> nodes = new ArrayList<>();
        // we’ll store v2; if we load v1 we convert on the fly
        public List<WireDtoV2> wires = new ArrayList<>();
    }

    /* ====== SAVE (deterministic ids & endpoints) ====== */
    public static void save(String chipName, Board board, CanvasPane canvas) throws IOException {
        ModelDto dto = new ModelDto();
        dto.chipName = chipName;

        // stable node order = the order GateViews are stored/painted in
        List<Map.Entry<Node, GateView>> ordered = new ArrayList<>(canvas.gateViews().entrySet());
        // if not already a LinkedHashMap, sort by layout to be deterministic:
        ordered.sort(Comparator
                .comparingDouble(e -> e.getValue().getLayoutY()*10000 + e.getValue().getLayoutX()));

        Map<Node,String> idOf = new LinkedHashMap<>();
        int i = 1;
        for (var e : ordered) {
            Node n = e.getKey();
            GateView gv = e.getValue();
            String id = "n" + (i++);
            idOf.put(n, id);

            NodeDto nd = new NodeDto();
            nd.id   = id;
            nd.type = n.name();
            nd.name = canvas.getName(n);
            nd.x = gv.getLayoutX();
            nd.y = gv.getLayoutY();
            dto.nodes.add(nd);
        }

        // wires: explicit endpoints
        for (Wire w : new ArrayList<>(board.wires())) {
            var v2 = new WireDtoV2();
            v2.from = epOf(w.from(), idOf);
            v2.to   = epOf(w.to(),   idOf);
            dto.wires.add(v2);
        }

        // write JSON (simple manual serializer)
        Files.writeString(chipsDir().resolve(chipName + ".json"), toJson(dto), UTF_8);
    }

    private static EpDto epOf(Pin p, Map<Node,String> idOf) {
        EpDto ep = new EpDto();
        ep.node = idOf.get(p.owner());
        ep.side = (p.kind() == Pin.Kind.INPUT) ? "IN" : "OUT";
        ep.index = indexOfPin(p);
        return ep;
    }
    private static int indexOfPin(Pin p) {
        List<Pin> list = (p.kind()== Pin.Kind.INPUT) ? p.owner().inputs() : p.owner().outputs();
        for (int i=0;i<list.size();i++) if (list.get(i)==p) return i;
        return 0;
    }

    public static LoadedModel loadModel(String chipName) throws IOException {
        return loadModel(chipName, new java.util.HashSet<>());
    }

    /* ====== LOAD model as-is ====== */
    public static LoadedModel loadModel(String chipName, java.util.Set<String> stack) throws IOException {
        if (!stack.add(chipName)) throw new IOException("Recursive chip reference: " + chipName);
        String json = java.nio.file.Files.readString(chipsDir().resolve(chipName + ".json"), UTF_8);
        var map = SimpleJson.parse(json);
        ModelDto dto = toModelDto(map);

        Board board = new Board();
        java.util.Map<String, Node> byId = new java.util.LinkedHashMap<>();

        // nodes
        for (NodeDto nd : dto.nodes) {
            Node n = makeNode(nd.type, stack);     // <-- use guarded makeNode
            board.addNode(n);
            byId.put(nd.id, n);
        }

        // wires (unchanged)
        for (WireDtoV2 w : dto.wires) {
            Node fn = byId.get(w.from.node);
            Node tn = byId.get(w.to.node);
            if (fn==null || tn==null) continue;
            Pin fp = pinBySideIndex(fn, w.from.side, w.from.index);
            Pin tp = pinBySideIndex(tn, w.to.side,   w.to.index);
            if (fp!=null && tp!=null) board.connect(fp, tp);
        }

        java.util.Map<Node,double[]> layout = new java.util.LinkedHashMap<>();
        for (NodeDto nd : dto.nodes) layout.put(byId.get(nd.id), new double[]{nd.x, nd.y});

        stack.remove(chipName);
        return new LoadedModel(board, layout, dto);
    }

    public record LoadedModel(Board board, Map<Node,double[]> layout, ModelDto dto) {}

    /* ====== Composite gate loader (unchanged logic) ====== */
    public static CompositeChip loadAsComposite(String chipName) throws IOException {
        LoadedModel lm = loadModel(chipName);
        List<CompositeChip.PinBinding> inputs  = new ArrayList<>();
        List<CompositeChip.PinBinding> outputs = new ArrayList<>();

        for (Node n : lm.board.nodes()) {
            if (n instanceof InputSwitch sw) {
                inputs.add(new CompositeChip.PinBinding("IN" + (inputs.size()+1), sw.outputs().get(0)));
            } else if (n instanceof OutputLamp lamp) {
                outputs.add(new CompositeChip.PinBinding("OUT" + (outputs.size()+1), lamp.inputs().get(0)));
            }
        }
        if (inputs.isEmpty())   lm.board.nodes().forEach(n -> n.inputs().forEach(p  -> inputs.add(new CompositeChip.PinBinding(p.label().isBlank()? "IN"+(inputs.size()+1):p.label(), p))));
        if (outputs.isEmpty())  lm.board.nodes().forEach(n -> n.outputs().forEach(p -> outputs.add(new CompositeChip.PinBinding(p.label().isBlank()? "OUT"+(outputs.size()+1):p.label(), p))));

        return new CompositeChip(lm.dto.chipName, lm.board, inputs, outputs);
    }

    private static Node makeNode(String type) {          // keep old one if used elsewhere
        try { return makeNode(type, new java.util.HashSet<>()); }
        catch (IOException e) { return new AndGate(); }
    }

    /* ====== Helpers ====== */
    private static Node makeNode(String type, java.util.Set<String> stack) throws IOException {
        if (PRIMITIVES.contains(type)) {
            return switch (type) {
                case "AND" -> new AndGate();
                case "OR" -> new OrGate();
                case "XOR" -> new XorGate();
                case "NOT" -> new NotGate();
                case "NAND" -> new NandGate();
                case "NOR" -> new NorGate();
                case "SW" -> new InputSwitch();
                case "LAMP" -> new OutputLamp();
                case "7SEG" -> new SevenSegDisplay();
                default -> new AndGate();
            };
        }
        // composite? (type is the chip name)
        if (chipExists(type)) {
            // Build a CompositeChip by loading the referenced chip model
            var lm = loadModel(type, stack);
            java.util.List<CompositeChip.PinBinding> ins  = new java.util.ArrayList<>();
            java.util.List<CompositeChip.PinBinding> outs = new java.util.ArrayList<>();

            // Same exposure rule as before (SW→inputs, LAMP→outputs), with fallback
            for (Node n : lm.board.nodes()) {
                if (n instanceof InputSwitch sw) {
                    ins.add(new CompositeChip.PinBinding("IN" + (ins.size()+1), sw.outputs().get(0)));
                } else if (n instanceof OutputLamp lamp) {
                    outs.add(new CompositeChip.PinBinding("OUT" + (outs.size()+1), lamp.inputs().get(0)));
                }
            }
            if (ins.isEmpty())  lm.board.nodes().forEach(n -> n.inputs().forEach(p  -> ins.add(new CompositeChip.PinBinding(p.label().isBlank()? "IN"+(ins.size()+1):p.label(), p))));
            if (outs.isEmpty()) lm.board.nodes().forEach(n -> n.outputs().forEach(p -> outs.add(new CompositeChip.PinBinding(p.label().isBlank()? "OUT"+(outs.size()+1):p.label(), p))));

            return new CompositeChip(type, lm.board, ins, outs);
        }
        // unknown → fallback
        return new AndGate();
    }
    private static Pin pinBySideIndex(Node owner, String side, int idx) {
        List<Pin> list = "IN".equals(side) ? owner.inputs() : owner.outputs();
        return (idx >= 0 && idx < list.size()) ? list.get(idx) : null;
    }
    /* ====== JSON glue ====== */

    // Convert parsed map -> ModelDto, supporting old/new wire formats
    private static ModelDto toModelDto(Map<String,Object> root) {
        ModelDto dto = new ModelDto();
        dto.chipName = (String) root.getOrDefault("chipName", "Chip");

        // nodes
        List<Object> nodes = (List<Object>) root.get("nodes");
        for (Object o : nodes) {
            var m = (Map<Object,Object>) o;
            NodeDto nd = new NodeDto();
            nd.id   = (String) m.get("id");
            nd.type = (String) m.get("type");
            nd.name = (String) m.getOrDefault("name", nd.type);
            nd.x = ((Number)m.getOrDefault("x", 140)).doubleValue();
            nd.y = ((Number)m.getOrDefault("y", 120)).doubleValue();
            dto.nodes.add(nd);
        }

        // wires: prefer v2; if missing, convert from v1
        Object wiresObj = root.get("wires");
        if (wiresObj instanceof List<?> list) {
            if (!list.isEmpty() && ((Map<?,?>)list.get(0)).containsKey("from")) {
                // new v2
                for (Object o : list) {
                    var m = (Map<?,?>) o;
                    var v2 = new WireDtoV2();
                    v2.from = mapToEp((Map<?,?>) m.get("from"));
                    v2.to   = mapToEp((Map<?,?>) m.get("to"));
                    dto.wires.add(v2);
                }
            } else {
                // old v1 -> convert: assume OUT->IN by label/index
                Map<String,NodeDto> ndById = dto.nodes.stream().collect(Collectors.toMap(n -> n.id, n -> n));
                for (Object o : list) {
                    var m = (Map<?,?>) o;
                    var v1 = new WireDtoV1();
                    v1.fromNode = (String) m.get("fromNode");
                    v1.fromPin  = (String) m.get("fromPin");
                    v1.toNode   = (String) m.get("toNode");
                    v1.toPin    = (String) m.get("toPin");
                    WireDtoV2 v2 = new WireDtoV2();
                    v2.from = new EpDto(); v2.from.node = v1.fromNode; v2.from.side = "OUT"; v2.from.index = parseOldIndex(v1.fromPin, false);
                    v2.to   = new EpDto(); v2.to.node   = v1.toNode;   v2.to.side   = "IN";  v2.to.index   = parseOldIndex(v1.toPin, true);
                    dto.wires.add(v2);
                }
            }
        }
        return dto;
    }

    private static EpDto mapToEp(Map<?,?> m){
        EpDto ep = new EpDto();
        ep.node = (String) m.get("node");
        ep.side = (String) m.get("side");
        ep.index = ((Number)m.get("index")).intValue();
        return ep;
    }

    private static int parseOldIndex(String token, boolean wantInput) {
        if (token != null && token.startsWith("#")) {
            try { return Integer.parseInt(token.substring(1)); } catch (Exception ignored) {}
        }
        // fallback to first pin
        return 0;
    }

    /* serialize (nodes + v2 wires) */
    private static String esc(String s){ return s.replace("\\","\\\\").replace("\"","\\\""); }
    private static String toJson(ModelDto m){
        StringBuilder sb=new StringBuilder();
        sb.append("{\"chipName\":\"").append(esc(m.chipName)).append("\",");
        sb.append("\"nodes\":[");
        for (int i=0;i<m.nodes.size();i++){
            NodeDto n=m.nodes.get(i);
            if(i>0) sb.append(',');
            sb.append("{\"id\":\"").append(esc(n.id)).append("\",")
                    .append("\"type\":\"").append(esc(n.type)).append("\",")
                    .append("\"name\":\"").append(esc(n.name)).append("\",")
                    .append("\"x\":").append(n.x).append(",\"y\":").append(n.y).append("}");
        }
        sb.append("],\"wires\":[");
        for (int i=0;i<m.wires.size();i++){
            var w=m.wires.get(i);
            if(i>0) sb.append(',');
            sb.append("{\"from\":")
                    .append("{\"node\":\"").append(esc(w.from.node)).append("\",\"side\":\"").append(w.from.side)
                    .append("\",\"index\":").append(w.from.index).append("},")
                    .append("\"to\":")
                    .append("{\"node\":\"").append(esc(w.to.node)).append("\",\"side\":\"").append(w.to.side)
                    .append("\",\"index\":").append(w.to.index).append("}}");
        }
        sb.append("]}");
        return sb.toString();
    }
}
