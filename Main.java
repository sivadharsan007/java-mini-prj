
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.io.*;

/**
 * Main.java
 * Mini-project: Coordinate Post-Disaster Aid
 * - Demonstrates Inheritance and Collections
 * - Single-file runnable example
 *
 * Compile: javac Main.java
 * Run:     java Main
 */

public class Main {

    // -------------------------
    // Domain classes (inheritance)
    // -------------------------
    static abstract class Person {
        protected final String id;
        protected String name;
        protected String phone;

        public Person(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String getId() { return id; }
        public String getName() { return name; }
    }

    static class Volunteer extends Person {
        private final Set<String> skills = new HashSet<>(); // e.g., "medical","logistics"
        private boolean available = true;

        public Volunteer(String id, String name) {
            super(id, name);
        }

        public void addSkill(String skill) { skills.add(skill.toLowerCase()); }
        public boolean hasSkill(String s) { return skills.contains(s.toLowerCase()); }
        public boolean isAvailable() { return available; }
        public void setAvailable(boolean a) { available = a; }

        @Override
        public String toString() {
            return "Volunteer{" + id + "," + name + ",skills=" + skills + ",avail=" + available + "}";
        }
    }

    static class Coordinator extends Person {
        public Coordinator(String id, String name) { super(id, name); }

        public void announce(String msg) {
            System.out.println("[Coordinator " + name + "]: " + msg);
        }
    }

    // -------------------------
    // Resource, Request, Location
    // -------------------------
    static class Resource {
        private final String id;
        private final String type; // e.g., "medical","food","shelter","water"
        private int quantity;

        public Resource(String id, String type, int quantity) {
            this.id = id; this.type = type.toLowerCase(); this.quantity = quantity;
        }

        public String getType() { return type; }
        public int getQuantity() { return quantity; }
        public void allocate(int q) { this.quantity = Math.max(0, this.quantity - q); }

        @Override
        public String toString() { return "Resource{" + id + "," + type + ",qty=" + quantity + "}"; }
    }

    static class Request {
        public final String id;
        public final String requesterName;
        public final String location;
        public final String category; // e.g., "medical","food"
        public final String description;
        public final String urgency; // "low","medium","high"

        public Request(String id, String requesterName, String location, String category, String description, String urgency) {
            this.id = id;
            this.requesterName = requesterName;
            this.location = location;
            this.category = category.toLowerCase();
            this.description = description;
            this.urgency = urgency.toLowerCase();
        }

        public int urgencyScore() {
            switch (urgency) {
                case "high": return 3;
                case "medium": return 2;
                default: return 1;
            }
        }

        @Override
        public String toString() {
            return "Request{" + id + "," + category + "," + urgency + "," + location + "," + description + "}";
        }
    }

    // -------------------------
    // Managers using Collections
    // -------------------------
    static class ResourceManager {
        private final Map<String, List<Resource>> resourcesByType = new HashMap<>();

        public void addResource(Resource r) {
            resourcesByType.computeIfAbsent(r.getType(), k -> new ArrayList<>()).add(r);
        }

        /**
         * Try allocate up to 'needed' from available resources of that type.
         * Returns allocated quantity.
         */
        public int allocateResource(String type, int needed) {
            type = type.toLowerCase();
            List<Resource> list = resourcesByType.getOrDefault(type, Collections.emptyList());
            int remaining = needed;
            // simple greedy allocation
            for (Resource r : list) {
                if (remaining <= 0) break;
                int canTake = Math.min(r.getQuantity(), remaining);
                r.allocate(canTake);
                remaining -= canTake;
            }
            return needed - remaining; // allocated
        }

        public String status() {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, List<Resource>> e : resourcesByType.entrySet()) {
                sb.append(e.getKey()).append(": ");
                for (Resource r : e.getValue()) sb.append(r.getQuantity()).append("(").append(r.id).append(") ");
                sb.append("\n");
            }
            return sb.toString();
        }
    }

    static class AssignmentManager {
        private final ResourceManager resourceManager;
        private final List<Volunteer> volunteers = new ArrayList<>();
        private final Coordinator coordinator;

        // Store assignments for reporting
        private final Map<String, String> assignments = new HashMap<>(); // requestId -> volunteerId

        public AssignmentManager(ResourceManager rm, Coordinator c) {
            this.resourceManager = rm;
            this.coordinator = c;
        }

        public void addVolunteer(Volunteer v) { volunteers.add(v); }

        /**
         * Process requests in order of urgency (PriorityQueue).
         */
        public void processRequests(List<Request> requests) {
            PriorityQueue<Request> pq = new PriorityQueue<>((a,b) -> Integer.compare(b.urgencyScore(), a.urgencyScore()));
            pq.addAll(requests);

            while (!pq.isEmpty()) {
                Request r = pq.poll();
                coordinator.announce("Processing request " + r.id + " (" + r.category + ", " + r.urgency + ")");

                // 1) Allocate resources (we assume need quantity 1 for simplicity)
                int neededQty = estimateNeed(r);
                int allocated = resourceManager.allocateResource(r.category, neededQty);

                if (allocated > 0) {
                    coordinator.announce("Allocated " + allocated + " unit(s) of " + r.category + " to request " + r.id);
                } else {
                    coordinator.announce("No resources available for " + r.category + " (request " + r.id + ")");
                }

                // 2) Assign volunteer with matching skill
                Volunteer vol = findAvailableVolunteerWithSkill(r.category);
                if (vol != null) {
                    vol.setAvailable(false);
                    assignments.put(r.id, vol.getId());
                    coordinator.announce("Assigned volunteer " + vol.getName() + " to request " + r.id + " at " + r.location);
                } else {
                    coordinator.announce("No available volunteer with skill '" + r.category + "' for request " + r.id);
                }
            }
        }

        // Very simple heuristic for "need"
        private int estimateNeed(Request r) {
            if ("high".equals(r.urgency)) return 3;
            if ("medium".equals(r.urgency)) return 2;
            return 1;
        }

        private Volunteer findAvailableVolunteerWithSkill(String skill) {
            for (Volunteer v : volunteers) {
                if (v.isAvailable() && v.hasSkill(skill)) return v;
            }
            return null;
        }

        public void printAssignmentsReport() {
            System.out.println("\n--- Assignments Report ---");
            if (assignments.isEmpty()) {
                System.out.println("No assignments have been made.");
            } else {
                for (Map.Entry<String, String> e : assignments.entrySet()) {
                    System.out.println("Request " + e.getKey() + " -> Volunteer " + e.getValue());
                }
            }
        }
    }

    // -------------------------
    // Simple CSV loader (requests)
    // -------------------------
    static class CSVLoader {
        /**
         * Loads requests from a simple CSV file.
         * Assumes header: id,requester_name,location,category,description,urgency
         */
        public static List<Request> loadRequestsFromCsv(String path) throws IOException {
            List<String> lines = Files.readAllLines(Paths.get(path));
            List<Request> out = new ArrayList<>();
            boolean first = true;
            for (String line : lines) {
                if (first) { first = false; continue; } // skip header
                if (line.trim().isEmpty()) continue;
                // naive CSV split (works for simple CSVs without embedded commas in fields)
                String[] cols = line.split(",", -1);
                if (cols.length < 6) continue;
                String id = cols[0].trim();
                String requester = cols[1].trim();
                String location = cols[2].trim();
                String category = cols[3].trim();
                String desc = cols[4].trim();
                String urgency = cols[5].trim();
                out.add(new Request(id, requester, location, category, desc, urgency));
            }
            return out;
        }
    }

    // -------------------------
    // Demo / main
    // -------------------------
    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        System.out.println("Post-Disaster Aid Coordinator (mini-project) - Java");
        System.out.println("Enter path to requests CSV (press Enter to use sample built-in requests):");
        String path = sc.nextLine().trim();

        List<Request> requests;
        if (path.isEmpty()) {
            requests = sampleRequests();
            System.out.println("Loaded built-in sample requests (" + requests.size() + ")");
        } else {
            try {
                requests = CSVLoader.loadRequestsFromCsv(path);
                System.out.println("Loaded " + requests.size() + " requests from CSV.");
            } catch (IOException ex) {
                System.err.println("Failed to read CSV: " + ex.getMessage());
                System.out.println("Falling back to sample requests.");
                requests = sampleRequests();
            }
        }

        // Create coordinator & resource manager
        Coordinator coord = new Coordinator("C1", "Arav");
        ResourceManager rm = new ResourceManager();

        // Add some resources
        rm.addResource(new Resource("R1", "medical", 5));
        rm.addResource(new Resource("R2", "food", 20));
        rm.addResource(new Resource("R3", "water", 30));
        rm.addResource(new Resource("R4", "shelter", 10));

        // Create volunteers
        AssignmentManager am = new AssignmentManager(rm, coord);
        Volunteer v1 = new Volunteer("V1", "Priya"); v1.addSkill("medical");
        Volunteer v2 = new Volunteer("V2", "Rahul"); v2.addSkill("food"); v2.addSkill("logistics");
        Volunteer v3 = new Volunteer("V3", "Zara"); v3.addSkill("water"); v3.addSkill("shelter");
        am.addVolunteer(v1); am.addVolunteer(v2); am.addVolunteer(v3);

        // Process requests
        am.processRequests(requests);

        // Print resource status + assignments
        System.out.println("\nResource status:\n" + rm.status());
        am.printAssignmentsReport();

        sc.close();
    }

    private static List<Request> sampleRequests() {
        List<Request> list = new ArrayList<>();
        list.add(new Request("1", "School A", "Block-12", "medical", "Need first aid & blood", "high"));
        list.add(new Request("2", "Resident B", "Block-13", "food", "Food for 50 families", "medium"));
        list.add(new Request("3", "Shelter Camp", "Field-1", "shelter", "Need tarpaulins", "high"));
        list.add(new Request("4", "Mobile Unit", "Road-5", "water", "Clean water required", "medium"));
        list.add(new Request("5", "Local Clinic", "Block-14", "medical", "More medicines", "low"));
        return list;
    }
}