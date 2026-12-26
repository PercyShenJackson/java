package src.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import src.exceptions.InvalidQuantityException;
import src.exceptions.InventoryFullException;
import src.model.Consumable;
import src.model.Equippable;
import src.model.Fruit;
import src.model.Item;
import src.model.Weapon;
import src.service.Inventory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class WebServer {
    private final HttpServer server;
    private final Inventory inventory;
    private final Runnable onStateChange;

    public WebServer(Inventory inventory, int port, Runnable onStateChange) throws IOException {
        this.inventory = inventory;
        this.onStateChange = onStateChange;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", this::handleRoot);
        server.createContext("/api/items", this::handleGetItems);
        server.createContext("/api/add-fruit", this::handleAddFruit);
        server.createContext("/api/add-weapon", this::handleAddWeapon);
        server.createContext("/api/edit-qty", this::handleEditQty);
        server.createContext("/api/use-equip", this::handleUseOrEquip);
        server.createContext("/api/remove", this::handleRemove);
        server.createContext("/api/save", this::handleSave);
        server.setExecutor(null);
    }

    public void start() {
        server.start();
        System.out.println("Web GUI running at http://localhost:" + server.getAddress().getPort());
    }

    public void stop() {
        server.stop(0);
    }

    private void notifyChange() {
        if (onStateChange != null) {
            onStateChange.run();
        }
    }

    private void handleRoot(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "text/plain", "Method Not Allowed");
            return;
        }
        sendResponse(exchange, 200, "text/html; charset=UTF-8", getHtmlPage());
    }

    private void handleGetItems(HttpExchange exchange) throws IOException {
        Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
        String search = params.getOrDefault("search", "");
        String category = params.getOrDefault("category", "All");
        String sort = params.getOrDefault("sort", "Default");

        List<Item> list = inventory.getFilteredAndSortedItems(search, category, sort);
        String itemsJson = list.stream().map(Item::toJSON).collect(Collectors.joining(","));
        String json = String.format(
            "{\"usedSlots\":%d,\"maxSlots\":%d,\"items\":[%s]}",
            inventory.getUsedSlots(),
            inventory.getMaxSlots(),
            itemsJson
        );
        sendResponse(exchange, 200, "application/json; charset=UTF-8", json);
    }

    private void handleAddFruit(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "application/json", "{\"error\":\"Method Not Allowed\"}");
            return;
        }
        try {
            Map<String, String> form = parseFormBody(exchange);
            String name = form.getOrDefault("name", "").trim();
            String type = form.getOrDefault("type", "").trim();
            int qty = Integer.parseInt(form.getOrDefault("qty", "0").trim());
            int heal = Integer.parseInt(form.getOrDefault("heal", "0").trim());

            if (name.isEmpty() || type.isEmpty()) {
                throw new IllegalArgumentException("All fields are required.");
            }
            if (name.contains(",") || type.contains(",")) {
                throw new IllegalArgumentException("Commas are not allowed.");
            }

            inventory.addItem(new Fruit(name, qty, type, heal));
            notifyChange();
            sendResponse(exchange, 200, "application/json", "{\"message\":\"Fruit added!\"}");
        } catch (NumberFormatException ex) {
            sendResponse(exchange, 400, "application/json", "{\"error\":\"Quantity and Heal must be valid numbers.\"}");
        } catch (InvalidQuantityException | InventoryFullException | IllegalArgumentException ex) {
            sendResponse(exchange, 400, "application/json", "{\"error\":\"" + escapeJson(ex.getMessage()) + "\"}");
        }
    }

    private void handleAddWeapon(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "application/json", "{\"error\":\"Method Not Allowed\"}");
            return;
        }
        try {
            Map<String, String> form = parseFormBody(exchange);
            String name = form.getOrDefault("name", "").trim();
            String type = form.getOrDefault("type", "").trim();
            int qty = Integer.parseInt(form.getOrDefault("qty", "0").trim());
            int damage = Integer.parseInt(form.getOrDefault("damage", "0").trim());

            if (name.isEmpty() || type.isEmpty()) {
                throw new IllegalArgumentException("All fields are required.");
            }
            if (name.contains(",") || type.contains(",")) {
                throw new IllegalArgumentException("Commas are not allowed.");
            }

            inventory.addItem(new Weapon(name, qty, damage, type));
            notifyChange();
            sendResponse(exchange, 200, "application/json", "{\"message\":\"Weapon added!\"}");
        } catch (NumberFormatException ex) {
            sendResponse(exchange, 400, "application/json", "{\"error\":\"Quantity and Damage must be valid numbers.\"}");
        } catch (InvalidQuantityException | InventoryFullException | IllegalArgumentException ex) {
            sendResponse(exchange, 400, "application/json", "{\"error\":\"" + escapeJson(ex.getMessage()) + "\"}");
        }
    }

    private void handleEditQty(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "application/json", "{\"error\":\"Method Not Allowed\"}");
            return;
        }
        try {
            Map<String, String> form = parseFormBody(exchange);
            String name = form.getOrDefault("name", "").trim();
            int qty = Integer.parseInt(form.getOrDefault("qty", "0").trim());

            Item item = inventory.findItem(name);
            if (item == null) {
                sendResponse(exchange, 404, "application/json", "{\"error\":\"Item not found.\"}");
                return;
            }
            if (qty < 0) {
                throw new InvalidQuantityException("Quantity cannot be negative.");
            } else if (qty == 0) {
                inventory.removeItem(name);
            } else {
                item.setQuantity(qty);
            }
            notifyChange();
            sendResponse(exchange, 200, "application/json", "{\"message\":\"Quantity updated.\"}");
        } catch (NumberFormatException ex) {
            sendResponse(exchange, 400, "application/json", "{\"error\":\"Please enter a valid number.\"}");
        } catch (InvalidQuantityException ex) {
            sendResponse(exchange, 400, "application/json", "{\"error\":\"" + escapeJson(ex.getMessage()) + "\"}");
        }
    }

    private void handleUseOrEquip(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "application/json", "{\"error\":\"Method Not Allowed\"}");
            return;
        }
        Map<String, String> form = parseFormBody(exchange);
        String name = form.getOrDefault("name", "").trim();
        Item item = inventory.findItem(name);

        if (item == null) {
            sendResponse(exchange, 404, "application/json", "{\"error\":\"Item not found.\"}");
            return;
        }
        String msg = "Updated " + name;
        if (item instanceof Consumable) {
            ((Consumable) item).consume();
            inventory.cleanEmptyItems();
            msg = "Consumed 1 " + name + "!";
        } else if (item instanceof Equippable) {
            ((Equippable) item).equip();
            msg = "Toggled equip status for " + name + ".";
        }
        notifyChange();
        sendResponse(exchange, 200, "application/json", "{\"message\":\"" + escapeJson(msg) + "\"}");
    }

    private void handleRemove(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "application/json", "{\"error\":\"Method Not Allowed\"}");
            return;
        }
        Map<String, String> form = parseFormBody(exchange);
        String name = form.getOrDefault("name", "").trim();
        inventory.removeItem(name);
        notifyChange();
        sendResponse(exchange, 200, "application/json", "{\"message\":\"Removed " + escapeJson(name) + "\"}");
    }

    private void handleSave(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "application/json", "{\"error\":\"Method Not Allowed\"}");
            return;
        }
        try {
            inventory.saveToFile();
            sendResponse(exchange, 200, "application/json", "{\"message\":\"Inventory saved to inventory.csv!\"}");
        } catch (IOException ex) {
            sendResponse(exchange, 500, "application/json", "{\"error\":\"" + escapeJson(ex.getMessage()) + "\"}");
        }
    }

    private Map<String, String> parseFormBody(HttpExchange exchange) throws IOException {
        InputStream is = exchange.getRequestBody();
        String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        return parseQuery(body);
    }

    private Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) {
            return map;
        }
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String val = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            map.put(key, val);
        }
        return map;
    }

    private void sendResponse(HttpExchange exchange, int status, String contentType, String response) throws IOException {
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static void main(String[] args) throws IOException {
        Inventory inv = new Inventory();
        inv.loadFromFile();
        WebServer server = new WebServer(inv, 8080, null);
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                inv.saveToFile();
                server.stop();
            } catch (IOException ignored) {
            }
        }));
    }

    private String getHtmlPage() {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>Java OOP Inventory Manager — Web GUI</title>
                <style>
                    :root {
                        --bg: #0f172a;
                        --card: #1e293b;
                        --border: #334155;
                        --text: #f8fafc;
                        --muted: #94a3b8;
                        --primary: #3b82f6;
                        --primary-hover: #2563eb;
                        --success: #10b981;
                        --warning: #f59e0b;
                        --danger: #ef4444;
                    }
                    * { box-sizing: border-box; font-family: system-ui, -apple-system, sans-serif; }
                    body { margin: 0; padding: 24px; background: var(--bg); color: var(--text); }
                    .container { max-width: 1050px; margin: 0 auto; }
                    header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 20px; flex-wrap: wrap; gap: 12px; }
                    h1 { margin: 0; font-size: 1.5rem; }
                    .badge { background: var(--card); border: 1px solid var(--border); padding: 6px 14px; border-radius: 999px; font-size: 0.9rem; color: var(--muted); }
                    .toolbar { display: flex; gap: 10px; flex-wrap: wrap; background: var(--card); padding: 14px; border-radius: 10px; border: 1px solid var(--border); margin-bottom: 16px; }
                    input, select { background: var(--bg); color: var(--text); border: 1px solid var(--border); padding: 8px 12px; border-radius: 6px; font-size: 0.95rem; }
                    input:focus, select:focus { outline: 2px solid var(--primary); border-color: transparent; }
                    button { border: none; padding: 8px 14px; border-radius: 6px; font-weight: 600; cursor: pointer; font-size: 0.9rem; transition: 0.15s; }
                    .btn-primary { background: var(--primary); color: white; }
                    .btn-primary:hover { background: var(--primary-hover); }
                    .btn-success { background: var(--success); color: #06281e; }
                    .btn-warning { background: var(--warning); color: #271a04; }
                    .btn-danger { background: var(--danger); color: white; }
                    .btn-ghost { background: #334155; color: var(--text); }
                    .grid-forms { display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 16px; margin-bottom: 20px; }
                    .card { background: var(--card); border: 1px solid var(--border); border-radius: 10px; padding: 16px; }
                    .card h2 { margin: 0 0 12px 0; font-size: 1.1rem; }
                    .form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; margin-bottom: 10px; }
                    table { width: 100%; border-collapse: collapse; background: var(--card); border-radius: 10px; overflow: hidden; border: 1px solid var(--border); }
                    th, td { padding: 12px 14px; text-align: left; border-bottom: 1px solid var(--border); }
                    th { background: #162032; color: var(--muted); font-size: 0.85rem; text-transform: uppercase; letter-spacing: 0.04em; }
                    tr:last-child td { border-bottom: none; }
                    .actions { display: flex; gap: 6px; flex-wrap: wrap; }
                    .toast { position: fixed; bottom: 20px; right: 20px; background: var(--card); border: 1px solid var(--border); padding: 12px 18px; border-radius: 8px; box-shadow: 0 10px 25px rgba(0,0,0,0.4); display: none; }
                    .toast.error { border-color: var(--danger); color: #fca5a5; }
                    .toast.ok { border-color: var(--success); color: #6ee7b7; }
                </style>
            </head>
            <body>
                <div class="container">
                    <header>
                        <h1>Java OOP Inventory Manager</h1>
                        <div style="display:flex; gap:10px; align-items:center;">
                            <span id="slotBadge" class="badge">Slots: 0 / 20</span>
                            <button class="btn-success" onclick="saveCsv()">Save CSV</button>
                        </div>
                    </header>

                    <div class="grid-forms">
                        <div class="card">
                            <h2>Add Fruit</h2>
                            <form onsubmit="addFruit(event)">
                                <div class="form-row">
                                    <input type="text" id="fName" placeholder="Name (e.g., Apple)" required>
                                    <input type="number" id="fQty" placeholder="Quantity" min="1" required>
                                </div>
                                <div class="form-row">
                                    <input type="text" id="fType" placeholder="Type (e.g., Citrus)" required>
                                    <input type="number" id="fHeal" placeholder="Heal HP" required>
                                </div>
                                <button type="submit" class="btn-primary">Add Fruit</button>
                            </form>
                        </div>

                        <div class="card">
                            <h2>Add Weapon</h2>
                            <form onsubmit="addWeapon(event)">
                                <div class="form-row">
                                    <input type="text" id="wName" placeholder="Name (e.g., Iron Sword)" required>
                                    <input type="number" id="wQty" placeholder="Quantity" min="1" required>
                                </div>
                                <div class="form-row">
                                    <input type="number" id="wDmg" placeholder="Damage" required>
                                    <input type="text" id="wType" placeholder="Type (e.g., Melee)" required>
                                </div>
                                <button type="submit" class="btn-primary">Add Weapon</button>
                            </form>
                        </div>
                    </div>

                    <div class="toolbar">
                        <input type="text" id="searchInput" placeholder="Search items by name..." oninput="loadItems()" style="flex:1; min-width:200px;">
                        <select id="categorySelect" onchange="loadItems()">
                            <option value="All">All Categories</option>
                            <option value="Fruit">Fruit</option>
                            <option value="Weapon">Weapon</option>
                        </select>
                        <select id="sortSelect" onchange="loadItems()">
                            <option value="Default">Sort: Default</option>
                            <option value="Name (A-Z)">Name (A-Z)</option>
                            <option value="Quantity (High-Low)">Quantity (High-Low)</option>
                            <option value="Category">Category</option>
                        </select>
                    </div>

                    <table>
                        <thead>
                            <tr>
                                <th>Category</th>
                                <th>Name</th>
                                <th>Quantity</th>
                                <th>Details</th>
                                <th>Actions</th>
                            </tr>
                        </thead>
                        <tbody id="tableBody"></tbody>
                    </table>
                </div>

                <div id="toast" class="toast"></div>

                <script>
                    function showToast(msg, isError = false) {
                        const t = document.getElementById('toast');
                        t.textContent = msg;
                        t.className = 'toast ' + (isError ? 'error' : 'ok');
                        t.style.display = 'block';
                        setTimeout(() => { t.style.display = 'none'; }, 3000);
                    }

                    async function postForm(url, data) {
                        const body = new URLSearchParams(data);
                        const res = await fetch(url, { method: 'POST', body });
                        const json = await res.json();
                        if (!res.ok) {
                            showToast(json.error || 'Operation failed', true);
                            return false;
                        }
                        if (json.message) showToast(json.message);
                        await loadItems();
                        return true;
                    }

                    async function loadItems() {
                        const search = encodeURIComponent(document.getElementById('searchInput').value);
                        const category = encodeURIComponent(document.getElementById('categorySelect').value);
                        const sort = encodeURIComponent(document.getElementById('sortSelect').value);

                        const res = await fetch(`/api/items?search=${search}&category=${category}&sort=${sort}`);
                        const data = await res.json();

                        document.getElementById('slotBadge').textContent = `Slots: ${data.usedSlots} / ${data.maxSlots}`;
                        const tbody = document.getElementById('tableBody');
                        tbody.innerHTML = '';

                        if (data.items.length === 0) {
                            tbody.innerHTML = '<tr><td colspan="5" style="text-align:center; color:#94a3b8;">No items found.</td></tr>';
                            return;
                        }

                        for (const item of data.items) {
                            const actionLabel = item.category === 'Fruit' ? 'Consume' : 'Equip / Unequip';
                            const tr = document.createElement('tr');
                            tr.innerHTML = `
                                <td>${item.category}</td>
                                <td><strong>${item.name}</strong></td>
                                <td>${item.quantity}</td>
                                <td>${item.details}</td>
                                <td class="actions">
                                    <button class="btn-warning" onclick="editQty('${item.name.replace(/'/g, "\\'")}', ${item.quantity})">Edit Qty</button>
                                    <button class="btn-ghost" onclick="useOrEquip('${item.name.replace(/'/g, "\\'")}')">${actionLabel}</button>
                                    <button class="btn-danger" onclick="removeItem('${item.name.replace(/'/g, "\\'")}')">Remove</button>
                                </td>
                            `;
                            tbody.appendChild(tr);
                        }
                    }

                    async function addFruit(e) {
                        e.preventDefault();
                        const ok = await postForm('/api/add-fruit', {
                            name: document.getElementById('fName').value,
                            qty: document.getElementById('fQty').value,
                            type: document.getElementById('fType').value,
                            heal: document.getElementById('fHeal').value
                        });
                        if (ok) e.target.reset();
                    }

                    async function addWeapon(e) {
                        e.preventDefault();
                        const ok = await postForm('/api/add-weapon', {
                            name: document.getElementById('wName').value,
                            qty: document.getElementById('wQty').value,
                            damage: document.getElementById('wDmg').value,
                            type: document.getElementById('wType').value
                        });
                        if (ok) e.target.reset();
                    }

                    async function editQty(name, currentQty) {
                        const val = prompt(`Enter new quantity for ${name} (0 to remove):`, currentQty);
                        if (val !== null) {
                            await postForm('/api/edit-qty', { name, qty: val });
                        }
                    }

                    async function useOrEquip(name) {
                        await postForm('/api/use-equip', { name });
                    }

                    async function removeItem(name) {
                        await postForm('/api/remove', { name });
                    }

                    async function saveCsv() {
                        await postForm('/api/save', {});
                    }

                    loadItems();
                </script>
            </body>
            </html>
            """;
    }
}
