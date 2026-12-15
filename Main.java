import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.Base64;

public class Main {
    private static final List<Student> students = new ArrayList<>();
    private static final Path DATA_FILE = Path.of("data", "students.tsv");
    private static int nextId = 1;

    static class Student {
        int id;
        String name;
        double m1, m2, m3;
        boolean present;
        Student(int id, String name, double m1, double m2, double m3, boolean present) {
            this.id=id; this.name=name; this.m1=m1; this.m2=m2; this.m3=m3; this.present=present;
        }
        double total() { return m1+m2+m3; }
        double average() { return total()/3.0; }
        String grade() {
            double a=average();
            if (a>=90) return "A+";
            if (a>=80) return "A";
            if (a>=70) return "B";
            if (a>=60) return "C";
            if (a>=50) return "D";
            return "F";
        }
    }

    public static void main(String[] args) throws Exception {
        loadData();
        if (args.length > 0 && args[0].equalsIgnoreCase("console")) {
            runConsole();
            return;
        }
        int port = 8080;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            try { port = Integer.parseInt(envPort); } catch (NumberFormatException ignored) {}
        }
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/api/students", Main::studentsApi);
        server.createContext("/api/add", e -> mutate(e, "add"));
        server.createContext("/api/update", e -> mutate(e, "update"));
        server.createContext("/api/delete", e -> mutate(e, "delete"));
        server.createContext("/", Main::serveStatic);
        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();
        System.out.println("Student Performance Management started: http://localhost:" + port);
        System.out.println("Data is saved in data/students.tsv");
    }

    private static synchronized void studentsApi(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equalsIgnoreCase("GET")) { send(ex,405,"Method not allowed","text/plain"); return; }
        StringBuilder out = new StringBuilder("[");
        List<Student> ordered = new ArrayList<>(students);
        ordered.sort(Comparator.comparingDouble(Student::total).reversed().thenComparing(s -> s.name.toLowerCase(Locale.ROOT)));
        for (int i=0;i<ordered.size();i++) {
            Student s=ordered.get(i);
            if(i>0) out.append(",");
            int rank=i+1;
            if(i>0 && Double.compare(s.total(),ordered.get(i-1).total())==0) rank = rankFor(ordered,i);
            out.append("{\"id\":").append(s.id)
               .append(",\"name\":\"").append(json(s.name)).append("\"")
               .append(",\"mark1\":").append(s.m1).append(",\"mark2\":").append(s.m2)
               .append(",\"mark3\":").append(s.m3).append(",\"total\":").append(s.total())
               .append(",\"average\":").append(String.format(Locale.US,"%.2f",s.average()))
               .append(",\"grade\":\"").append(s.grade()).append("\"")
               .append(",\"present\":").append(s.present).append(",\"rank\":").append(rank).append("}");
        }
        out.append("]");
        send(ex,200,out.toString(),"application/json; charset=utf-8");
    }
    private static int rankFor(List<Student> list, int index) {
        double total=list.get(index).total();
        for(int j=index-1;j>=0;j--) if(Double.compare(list.get(j).total(),total)==0) return j+1;
        return index+1;
    }

    private static synchronized void mutate(HttpExchange ex, String action) throws IOException {
        if (!ex.getRequestMethod().equalsIgnoreCase("POST")) { send(ex,405,"Method not allowed","text/plain"); return; }
        Map<String,String> p=parseForm(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        try {
            if (action.equals("delete")) {
                int id=Integer.parseInt(p.getOrDefault("id","0"));
                students.removeIf(s -> s.id==id);
            } else {
                String name=p.getOrDefault("name","").trim();
                if(name.isBlank()) throw new IllegalArgumentException("Student name is required.");
                double a=number(p,"mark1"), b=number(p,"mark2"), c=number(p,"mark3");
                if(a<0||a>100||b<0||b>100||c<0||c>100) throw new IllegalArgumentException("Each mark must be between 0 and 100.");
                boolean present = p.getOrDefault("present","true").equalsIgnoreCase("true");
                if(action.equals("add")) students.add(new Student(nextId++,name,a,b,c,present));
                else {
                    int id=Integer.parseInt(p.getOrDefault("id","0"));
                    Student s=students.stream().filter(x->x.id==id).findFirst().orElseThrow(()->new IllegalArgumentException("Student not found."));
                    s.name=name; s.m1=a; s.m2=b; s.m3=c; s.present=present;
                }
            }
            saveData();
            send(ex,200,"{\"success\":true}","application/json; charset=utf-8");
        } catch (Exception err) {
            send(ex,400,"{\"success\":false,\"error\":\""+json(err.getMessage()==null?"Invalid request":err.getMessage())+"\"}","application/json; charset=utf-8");
        }
    }
    private static double number(Map<String,String> p,String key) {
        try { return Double.valueOf(p.getOrDefault(key,"")).doubleValue(); }
        catch(Exception e){ throw new IllegalArgumentException("Enter valid marks for all three subjects."); }
    }
    private static Map<String,String> parseForm(String body) {
        Map<String,String> map=new HashMap<>();
        for(String pair:body.split("&")) {
            String[] kv=pair.split("=",2);
            if(kv.length==2) map.put(URLDecoder.decode(kv[0],StandardCharsets.UTF_8),URLDecoder.decode(kv[1],StandardCharsets.UTF_8));
        }
        return map;
    }
    private static void runConsole() {
        try(Scanner sc=new Scanner(System.in)) {
            System.out.print("Number of students: ");
            int n=Integer.parseInt(sc.nextLine().trim());
            if(n<1||n>100) throw new IllegalArgumentException("Enter a number from 1 to 100.");
            for(int i=0;i<n;i++) {
                System.out.println("\\nStudent "+(i+1));
                System.out.print("Name: "); String name=sc.nextLine().trim();
                double[] m=new double[3];
                for(int j=0;j<3;j++) {
                    System.out.print("Subject "+(j+1)+" mark (0-100): ");
                    m[j]=Double.valueOf(sc.nextLine().trim()).doubleValue();
                    if(m[j]<0||m[j]>100) throw new IllegalArgumentException("Marks must be from 0 to 100.");
                }
                System.out.print("Attendance (P/A): ");
                char ch=Character.toUpperCase(sc.nextLine().trim().charAt(0));
                if(!Character.isLetter(ch)) ch='A';
                students.add(new Student(nextId++,name,m[0],m[1],m[2],ch=='P'));
            }
            saveData();
            students.sort(Comparator.comparingDouble(Student::total).reversed());
            System.out.println("\\nRANK  NAME                 TOTAL   GRADE");
            int rank=0; double previous=-1;
            for(int i=0;i<students.size();i++) {
                Student s=students.get(i);
                if(Double.compare(s.total(),previous)!=0) rank=i+1;
                System.out.printf(Locale.US,"%-5d %-20s %6.1f   %s%n",rank,s.name,s.total(),s.grade());
                previous=s.total();
            }
        } catch(Exception e) { System.out.println("Input error: "+e.getMessage()); }
    }
    private static void loadData() throws IOException {
        Files.createDirectories(DATA_FILE.getParent());
        if(!Files.exists(DATA_FILE)) return;
        for(String line:Files.readAllLines(DATA_FILE,StandardCharsets.UTF_8)) {
            String[] x=line.split("\\t",-1);
            if(x.length!=7) continue;
            try {
                int id=Integer.parseInt(x[0]);
                String name=new String(Base64.getDecoder().decode(x[1]),StandardCharsets.UTF_8);
                students.add(new Student(id,name,Double.parseDouble(x[2]),Double.parseDouble(x[3]),Double.parseDouble(x[4]),Boolean.parseBoolean(x[5])));
                nextId=Math.max(nextId,id+1);
            } catch(Exception ignored) {}
        }
    }
    private static void saveData() throws IOException {
        Files.createDirectories(DATA_FILE.getParent());
        List<String> lines=new ArrayList<>();
        for(Student s:students) lines.add(s.id+"\\t"+Base64.getEncoder().encodeToString(s.name.getBytes(StandardCharsets.UTF_8))+"\\t"+s.m1+"\\t"+s.m2+"\\t"+s.m3+"\\t"+s.present+"\\t-");
        Files.write(DATA_FILE,lines,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
    }
    private static void serveStatic(HttpExchange ex) throws IOException {
        String path=ex.getRequestURI().getPath();
        if(path.equals("/")) path="/index.html";
        if(path.contains("..")) { send(ex,400,"Bad request","text/plain"); return; }
        Path file=Path.of("frontend",path.substring(1)).normalize();
        if(!Files.exists(file)||Files.isDirectory(file)) { send(ex,404,"Not found","text/plain"); return; }
        String type=path.endsWith(".css")?"text/css; charset=utf-8":path.endsWith(".js")?"application/javascript; charset=utf-8":"text/html; charset=utf-8";
        send(ex,200,Files.readString(file,StandardCharsets.UTF_8),type);
    }
    private static String json(String s) {
        if(s==null) return "";
        return s.replace("\\\\","\\\\\\\\").replace("\"","\\\\\"").replace("\\n","\\\\n").replace("\\r","\\\\r");
    }
    private static void send(HttpExchange ex,int code,String body,String type) throws IOException {
        byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type",type);
        ex.getResponseHeaders().set("X-Content-Type-Options","nosniff");
        ex.sendResponseHeaders(code,bytes.length);
        try(OutputStream os=ex.getResponseBody()){os.write(bytes);}
    }
}
