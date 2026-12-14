
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import com.sun.net.httpserver.*;

public class Main {

    static Scanner sc = new Scanner(System.in);

    static class Student {
        String name;
        int m1, m2, m3;
        int total;
        double average;
        String grade;
        int rank;

        Student(String name, int m1, int m2, int m3) {
            this.name = formatName(name);
            this.m1 = m1;
            this.m2 = m2;
            this.m3 = m3;

            total = m1 + m2 + m3;

            Double avg = Double.valueOf(total / 3.0);
            average = avg.doubleValue();

            grade = getGrade(average);
        }
    }

    static String formatName(String name) {
        name = name.trim();

        if (name.isEmpty()) {
            throw new IllegalArgumentException("Name cannot be empty.");
        }

        boolean hasLetter = false;

        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);

            if (Character.isLetter(ch)) {
                hasLetter = true;
                if (i == 0 || Character.isWhitespace(name.charAt(i - 1))) {
                    name = name.substring(0, i)
                            + Character.toUpperCase(ch)
                            + name.substring(i + 1);
                }
            } else if (!Character.isWhitespace(ch)
                    && ch != '-' && ch != '\'' && ch != '.') {
                throw new IllegalArgumentException("Invalid student name.");
            }
        }

        if (!hasLetter) {
            throw new IllegalArgumentException("Name must contain letters.");
        }

        return name;
    }

    static String getGrade(double average) {
        if (average >= 90) return "A+";
        if (average >= 80) return "A";
        if (average >= 70) return "B";
        if (average >= 60) return "C";
        if (average >= 50) return "D";
        return "F";
    }

    static void validateMarks(int m1, int m2, int m3) {
        if (m1 < 0 || m1 > 100 ||
            m2 < 0 || m2 > 100 ||
            m3 < 0 || m3 > 100) {
            throw new IllegalArgumentException(
                "Marks must be between 0 and 100."
            );
        }
    }

    static void createRanks(ArrayList<Student> students) {
        students.sort((a, b) ->
            Integer.compare(b.total, a.total)
        );

        int previousTotal = -1;
        int currentRank = 0;

        for (int i = 0; i < students.size(); i++) {
            Student s = students.get(i);

            if (i == 0 || s.total != previousTotal) {
                currentRank = i + 1;
            }

            s.rank = currentRank;
            previousTotal = s.total;
        }
    }

    static void printRankList(ArrayList<Student> students) {
        createRanks(students);

        System.out.println("\n========== STUDENT RANK LIST ==========");
        System.out.printf(
            "%-6s %-20s %-8s %-8s %-8s %-8s %-10s %-8s%n",
            "Rank", "Name", "Sub1", "Sub2", "Sub3",
            "Total", "Average", "Grade"
        );

        for (Student s : students) {
            System.out.printf(
                "%-6d %-20s %-8d %-8d %-8d %-8d %-10.2f %-8s%n",
                s.rank, s.name, s.m1, s.m2, s.m3,
                s.total, s.average, s.grade
            );
        }
    }

    static int readInt(String message, int min, int max) {
        while (true) {
            System.out.print(message);
            String input = sc.nextLine().trim();

            try {
                int value = Integer.parseInt(input);

                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException e) {
                // Ask again.
            }

            System.out.println("Enter a number between " + min + " and " + max + ".");
        }
    }

    static void runScannerMode() {
        ArrayList<Student> students = new ArrayList<>();

        System.out.println("===== STUDENT MARKS PROCESSOR =====");

        int n = readInt("Enter number of students: ", 1, 100);

        for (int i = 0; i < n; i++) {
            System.out.println("\nStudent " + (i + 1));

            String name;

            while (true) {
                System.out.print("Enter student name: ");
                name = sc.nextLine();

                try {
                    name = formatName(name);
                    break;
                } catch (IllegalArgumentException e) {
                    System.out.println(e.getMessage());
                }
            }

            int m1 = readInt("Enter Subject 1 marks: ", 0, 100);
            int m2 = readInt("Enter Subject 2 marks: ", 0, 100);
            int m3 = readInt("Enter Subject 3 marks: ", 0, 100);

            students.add(new Student(name, m1, m2, m3));
        }

        printRankList(students);
    }

    static void send(HttpExchange exchange, int status, String response)
            throws IOException {
        byte[] data = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(
            "Content-Type", "application/json; charset=UTF-8"
        );
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(status, data.length);

        try (OutputStream os = exchange.getResponseBody()) {
            os.write(data);
        }
    }

    static void serveFile(HttpExchange exchange, String file, String type)
            throws IOException {
        File f = new File("frontend", file);

        if (!f.exists()) {
            byte[] data = "File not found".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(404, data.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(data);
            }
            return;
        }

        byte[] data = java.nio.file.Files.readAllBytes(f.toPath());
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(200, data.length);

        try (OutputStream os = exchange.getResponseBody()) {
            os.write(data);
        }
    }

    static Map<String, String> parseForm(String body) {
        Map<String, String> map = new HashMap<>();

        for (String pair : body.split("&")) {
            String[] parts = pair.split("=", 2);

            String key = URLDecoder.decode(
                parts[0], StandardCharsets.UTF_8
            );

            String value = parts.length > 1
                ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                : "";

            map.put(key, value);
        }

        return map;
    }

    static String jsonEscape(String value) {
        return value.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r");
    }

    static void process(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            send(exchange, 405, "{\"error\":\"POST required\"}");
            return;
        }

        try {
            String body = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
            );

            Map<String, String> data = parseForm(body);

            int n = Integer.parseInt(data.get("count"));

            if (n < 1 || n > 100) {
                throw new IllegalArgumentException("Enter 1 to 100 students.");
            }

            ArrayList<Student> students = new ArrayList<>();

            for (int i = 0; i < n; i++) {
                String name = data.get("name" + i);

                int m1 = Integer.parseInt(data.get("m1_" + i));
                int m2 = Integer.parseInt(data.get("m2_" + i));
                int m3 = Integer.parseInt(data.get("m3_" + i));

                validateMarks(m1, m2, m3);

                students.add(new Student(name, m1, m2, m3));
            }

            createRanks(students);

            StringBuilder json = new StringBuilder("{\"students\":[");

            for (int i = 0; i < students.size(); i++) {
                Student s = students.get(i);

                if (i > 0) json.append(",");

                json.append("{")
                    .append("\"rank\":").append(s.rank).append(",")
                    .append("\"name\":\"").append(jsonEscape(s.name)).append("\",")
                    .append("\"m1\":").append(s.m1).append(",")
                    .append("\"m2\":").append(s.m2).append(",")
                    .append("\"m3\":").append(s.m3).append(",")
                    .append("\"total\":").append(s.total).append(",")
                    .append("\"average\":").append(s.average).append(",")
                    .append("\"grade\":\"").append(s.grade).append("\"")
                    .append("}");
            }

            json.append("]}");
            send(exchange, 200, json.toString());

        } catch (Exception e) {
            send(exchange, 400,
                "{\"error\":\"" + jsonEscape(e.getMessage() == null
                    ? "Invalid input" : e.getMessage()) + "\"}");
        }
    }

    public static void main(String[] args) throws Exception {

        if (args.length > 0 && args[0].equalsIgnoreCase("console")) {
            runScannerMode();
            return;
        }

        int port = Integer.parseInt(
    System.getenv().getOrDefault("PORT", "8080")
);

HttpServer server = HttpServer.create(
    new InetSocketAddress("0.0.0.0", port), 0
);

        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();

            if (path.equals("/") || path.equals("/index.html")) {
                serveFile(exchange, "index.html", "text/html; charset=UTF-8");
            } else if (path.equals("/style.css")) {
                serveFile(exchange, "style.css", "text/css; charset=UTF-8");
            } else if (path.equals("/script.js")) {
                serveFile(exchange, "script.js",
                    "application/javascript; charset=UTF-8");
            } else {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
            }
        });

        server.createContext("/process", Main::process);

        server.setExecutor(null);
        server.start();

        System.out.println("Student Marks Processor is running!");
        System.out.println("Open http://localhost:8080");
    }
}
