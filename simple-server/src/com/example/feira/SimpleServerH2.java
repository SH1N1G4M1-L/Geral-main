package com.example.feira;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.concurrent.Executors;

/**
 * Simple HTTP server with H2 persistence (file-based).
 * - Serves static files from ./src/main/resources/static
 * - REST API on /api/products and /api/vendors
 *
 * How to compile/run (see run-no-maven.sh for convenience):
 * 1) Download H2 jar (example version used here: 2.2.220)
 *    wget -O h2.jar https://repo1.maven.org/maven2/com/h2database/h2/2.2.220/h2-2.2.220.jar
 * 2) Compile:
 *    javac -d out -cp h2.jar simple-server/src/com/example/feira/SimpleServerH2.java
 * 3) Run:
 *    java -cp out:./h2.jar com.example.feira.SimpleServerH2      (Linux/Mac)
 *    java -cp out;.\h2.jar com.example.feira.SimpleServerH2     (Windows)
 */
public class SimpleServerH2 {

    private static final Path STATIC_ROOT = Path.of("src", "main", "resources", "static");
    private static final String JDBC_URL = "jdbc:h2:./data/feira;AUTO_SERVER=TRUE";
    private static final String JDBC_USER = "sa";
    private static final String JDBC_PASS = "";

    public static void main(String[] args) throws Exception {
        initDatabase();

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/api/products", new ApiHandler("products"));
        server.createContext("/api/vendors", new ApiHandler("vendors"));
        server.createContext("/", new StaticFileHandler(STATIC_ROOT));
        server.setExecutor(Executors.newFixedThreadPool(8));
        System.out.println("Servidor iniciado em http://localhost:8080");
        server.start();
    }

    private static void initDatabase() throws SQLException {
        try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
             Statement s = c.createStatement()) {
            s.executeUpdate(
                "CREATE TABLE IF NOT EXISTS products (" +
                "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "name VARCHAR(255), price DOUBLE, quantity INT, description VARCHAR(1000)" +
                ")"
            );
            s.executeUpdate(
                "CREATE TABLE IF NOT EXISTS vendors (" +
                "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "name VARCHAR(255), doc VARCHAR(100), phone VARCHAR(100)" +
                ")"
            );
        }
    }

    static class ApiHandler implements HttpHandler {
        private final String resource;
        ApiHandler(String resource) { this.resource = resource; }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
                exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
                if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(204, -1);
                    return;
                }

                String method = exchange.getRequestMethod();
                String path = exchange.getRequestURI().getPath(); // /api/products or /api/products/1
                Long id = null;
                String[] parts = path.split("/");
                if (parts.length >= 4) {
                    try { id = Long.parseLong(parts[3]); } catch (Exception ignored) {}
                }

                if ("products".equals(resource)) {
                    handleProducts(exchange, method, id);
                } else {
                    handleVendors(exchange, method, id);
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
            }
        }

        // ---------- Products ----------
        private void handleProducts(HttpExchange ex, String method, Long id) throws IOException, SQLException {
            if ("GET".equalsIgnoreCase(method)) {
                if (id == null) {
                    sendJson(ex, 200, listProductsJson());
                } else {
                    String j = getProductJson(id);
                    if (j == null) { sendJson(ex,404,"{\"error\":\"Not found\"}"); return; }
                    sendJson(ex,200,j);
                }
            } else if ("POST".equalsIgnoreCase(method)) {
                String body = readAll(ex);
                long newId = insertProduct(body);
                String created = getProductJson(newId);
                sendJson(ex, 201, created);
            } else if ("PUT".equalsIgnoreCase(method)) {
                if (id == null) { sendJson(ex,400,"{\"error\":\"Missing id\"}"); return; }
                String body = readAll(ex);
                boolean ok = updateProduct(id, body);
                if (!ok) { sendJson(ex,404,"{\"error\":\"Not found\"}"); return; }
                sendJson(ex,200,getProductJson(id));
            } else if ("DELETE".equalsIgnoreCase(method)) {
                if (id == null) { sendJson(ex,400,"{\"error\":\"Missing id\"}"); return; }
                boolean removed = deleteProduct(id);
                if (!removed) { sendJson(ex,404,"{\"error\":\"Not found\"}"); return; }
                ex.sendResponseHeaders(204, -1);
            } else {
                sendJson(ex,405,"{\"error\":\"Method not allowed\"}");
            }
        }

        // ---------- Vendors ----------
        private void handleVendors(HttpExchange ex, String method, Long id) throws IOException, SQLException {
            if ("GET".equalsIgnoreCase(method)) {
                if (id == null) {
                    sendJson(ex,200,listVendorsJson());
                } else {
                    String j = getVendorJson(id);
                    if (j == null) { sendJson(ex,404,"{\"error\":\"Not found\"}"); return; }
                    sendJson(ex,200,j);
                }
            } else if ("POST".equalsIgnoreCase(method)) {
                String body = readAll(ex);
                long newId = insertVendor(body);
                sendJson(ex,201,getVendorJson(newId));
            } else if ("PUT".equalsIgnoreCase(method)) {
                if (id == null) { sendJson(ex,400,"{\"error\":\"Missing id\"}"); return; }
                String body = readAll(ex);
                boolean ok = updateVendor(id, body);
                if (!ok) { sendJson(ex,404,"{\"error\":\"Not found\"}"); return; }
                sendJson(ex,200,getVendorJson(id));
            } else if ("DELETE".equalsIgnoreCase(method)) {
                if (id == null) { sendJson(ex,400,"{\"error\":\"Missing id\"}"); return; }
                boolean removed = deleteVendor(id);
                if (!removed) { sendJson(ex,404,"{\"error\":\"Not found\"}"); return; }
                ex.sendResponseHeaders(204, -1);
            } else {
                sendJson(ex,405,"{\"error\":\"Method not allowed\"}");
            }
        }

        // ---------- Product DB operations ----------
        private String listProductsJson() throws SQLException {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement("SELECT id,name,price,quantity,description FROM products ORDER BY id")) {
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if (!first) sb.append(",");
                        sb.append(productRowToJson(rs));
                        first = false;
                    }
                }
            }
            sb.append("]");
            return sb.toString();
        }

        private String getProductJson(long id) throws SQLException {
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement("SELECT id,name,price,quantity,description FROM products WHERE id = ?")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return productRowToJson(rs);
                }
            }
            return null;
        }

        private long insertProduct(String json) throws SQLException {
            String name = extractString(json, "name");
            Double price = extractDouble(json, "price");
            Integer qty = extractInt(json, "quantity");
            String desc = extractString(json, "description");
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement(
                         "INSERT INTO products(name,price,quantity,description) VALUES(?,?,?,?)",
                         Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, name);
                if (price == null) ps.setNull(2, Types.DOUBLE); else ps.setDouble(2, price);
                if (qty == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, qty);
                ps.setString(4, desc);
                ps.executeUpdate();
                try (ResultSet g = ps.getGeneratedKeys()) {
                    if (g.next()) return g.getLong(1);
                }
            }
            return -1;
        }

        private boolean updateProduct(long id, String json) throws SQLException {
            String name = extractString(json, "name");
            String desc = extractString(json, "description");
            Double price = extractDouble(json, "price");
            Integer qty = extractInt(json, "quantity");

            StringBuilder sql = new StringBuilder("UPDATE products SET ");
            boolean first = true;
            if (name != null) { sql.append("name=?"); first = false; }
            if (price != null) { if (!first) sql.append(","); sql.append("price=?"); first = false; }
            if (qty != null) { if (!first) sql.append(","); sql.append("quantity=?"); first = false; }
            if (desc != null) { if (!first) sql.append(","); sql.append("description=?"); first = false; }
            if (first) return true; // nothing to update

            sql.append(" WHERE id=?");
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement(sql.toString())) {
                int idx = 1;
                if (name != null) ps.setString(idx++, name);
                if (price != null) ps.setDouble(idx++, price);
                if (qty != null) ps.setInt(idx++, qty);
                if (desc != null) ps.setString(idx++, desc);
                ps.setLong(idx, id);
                int updated = ps.executeUpdate();
                return updated > 0;
            }
        }

        private boolean deleteProduct(long id) throws SQLException {
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement("DELETE FROM products WHERE id = ?")) {
                ps.setLong(1, id);
                return ps.executeUpdate() > 0;
            }
        }

        // ---------- Vendor DB operations ----------
        private String listVendorsJson() throws SQLException {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement("SELECT id,name,doc,phone FROM vendors ORDER BY id")) {
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if (!first) sb.append(",");
                        sb.append(vendorRowToJson(rs));
                        first = false;
                    }
                }
            }
            sb.append("]");
            return sb.toString();
        }

        private String getVendorJson(long id) throws SQLException {
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement("SELECT id,name,doc,phone FROM vendors WHERE id = ?")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return vendorRowToJson(rs);
                }
            }
            return null;
        }

        private long insertVendor(String json) throws SQLException {
            String name = extractString(json, "name");
            String doc = extractString(json, "doc");
            String phone = extractString(json, "phone");
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement(
                         "INSERT INTO vendors(name,doc,phone) VALUES(?,?,?)",
                         Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, name);
                ps.setString(2, doc);
                ps.setString(3, phone);
                ps.executeUpdate();
                try (ResultSet g = ps.getGeneratedKeys()) {
                    if (g.next()) return g.getLong(1);
                }
            }
            return -1;
        }

        private boolean updateVendor(long id, String json) throws SQLException {
            String name = extractString(json, "name");
            String doc = extractString(json, "doc");
            String phone = extractString(json, "phone");

            StringBuilder sql = new StringBuilder("UPDATE vendors SET ");
            boolean first = true;
            if (name != null) { sql.append("name=?"); first = false; }
            if (doc != null) { if (!first) sql.append(","); sql.append("doc=?"); first = false; }
            if (phone != null) { if (!first) sql.append(","); sql.append("phone=?"); first = false; }
            if (first) return true;

            sql.append(" WHERE id=?");
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement(sql.toString())) {
                int idx = 1;
                if (name != null) ps.setString(idx++, name);
                if (doc != null) ps.setString(idx++, doc);
                if (phone != null) ps.setString(idx++, phone);
                ps.setLong(idx, id);
                return ps.executeUpdate() > 0;
            }
        }

        private boolean deleteVendor(long id) throws SQLException {
            try (Connection c = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
                 PreparedStatement ps = c.prepareStatement("DELETE FROM vendors WHERE id = ?")) {
                ps.setLong(1, id);
                return ps.executeUpdate() > 0;
            }
        }

        // ---------- Row -> JSON helpers ----------
        private String productRowToJson(ResultSet rs) throws SQLException {
            long id = rs.getLong("id");
            String name = rs.getString("name");
            Object priceObj = rs.getObject("price");
            Object qtyObj = rs.getObject("quantity");
            String desc = rs.getString("description");

            String pricePart = (priceObj == null) ? "null" : String.valueOf(rs.getDouble("price"));
            String qtyPart = (qtyObj == null) ? "null" : String.valueOf(rs.getInt("quantity"));

            StringBuilder sb = new StringBuilder();
            sb.append("{");
            sb.append("\"id\":").append(id);
            sb.append(",\"name\":\"").append(escapeJson(name)).append("\"");
            sb.append(",\"price\":").append(pricePart);
            sb.append(",\"quantity\":").append(qtyPart);
            sb.append(",\"description\":\"").append(escapeJson(desc)).append("\"");
            sb.append("}");
            return sb.toString();
        }

        private String vendorRowToJson(ResultSet rs) throws SQLException {
            long id = rs.getLong("id");
            String name = rs.getString("name");
            String doc = rs.getString("doc");
            String phone = rs.getString("phone");

            StringBuilder sb = new StringBuilder();
            sb.append("{");
            sb.append("\"id\":").append(id);
            sb.append(",\"name\":\"").append(escapeJson(name)).append("\"");
            sb.append(",\"doc\":\"").append(escapeJson(doc)).append("\"");
            sb.append(",\"phone\":\"").append(escapeJson(phone)).append("\"");
            sb.append("}");
            return sb.toString();
        }

        // ---------- Utility ----------
        private String readAll(HttpExchange ex) throws IOException {
            return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    // Static file server (same behavior as before)
    static class StaticFileHandler implements HttpHandler {
        private final Path root;
        StaticFileHandler(Path root) { this.root = root; }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod();
            if ("OPTIONS".equalsIgnoreCase(method)) {
                exchange.getResponseHeaders().add("Access-Control-Allow-Origin","*");
                exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
                exchange.getResponseHeaders().add("Access-Control-Allow-Headers","Content-Type");
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String rawPath = exchange.getRequestURI().getPath();
            if (rawPath.equals("/")) rawPath = "/product.html";
            if (rawPath.contains("..")) { exchange.sendResponseHeaders(403, -1); return; }
            Path file = root.resolve(rawPath.substring(1));
            if (!Files.exists(file) || Files.isDirectory(file)) { exchange.sendResponseHeaders(404, -1); return; }
            String mime = URLConnection.guessContentTypeFromName(file.getFileName().toString());
            if (mime == null) mime = "application/octet-stream";
            exchange.getResponseHeaders().set("Content-Type", mime + "; charset=UTF-8");
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            byte[] bytes = Files.readAllBytes(file);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) { os.write(bytes); }
        }
    }

    // ---------- Small JSON helpers (regex-based) ----------
    private static String extractString(String json, String field) {
        if (json == null) return null;
        String pattern = "\"" + field + "\"\\s*:\\s*\"([^\"]*)\"";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        if (m.find()) return m.group(1);
        return null;
    }

    private static Double extractDouble(String json, String field) {
        if (json == null) return null;
        String pattern = "\"" + field + "\"\\s*:\\s*([-+]?\\d*\\.?\\d+(?:[eE][-+]?\\d+)?)";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        if (m.find()) {
            try { return Double.parseDouble(m.group(1)); } catch (Exception e) { return null; }
        }
        return null;
    }

    private static Integer extractInt(String json, String field) {
        if (json == null) return null;
        String pattern = "\"" + field + "\"\\s*:\\s*([-+]?\\d+)";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)); } catch (Exception e) { return null; }
        }
        return null;
    }

    private static void sendJson(HttpExchange ex, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
        ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private static String readAll(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}