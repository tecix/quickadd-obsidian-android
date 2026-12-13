package vn.ct.quickcapture;

import java.util.*;

public class RunTest {
    static class Mem implements Store {
        Map<String, String> m = new LinkedHashMap<>();
        public String readText(String p) { return m.get(p); }
        public void writeText(String p, String c) { m.put(p, c); }
    }

    public static void main(String[] a) throws Exception {
        String data = "{\"choices\":["
                + "{\"id\":\"t1\",\"name\":\"Add a Task\",\"type\":\"Capture\",\"command\":true,\"captureTo\":\"Daily/{{DATE:YYYY-MM-DD}}\",\"captureToActiveFile\":false,"
                + "\"createFileIfItDoesntExist\":{\"enabled\":true,\"createWithTemplate\":true,\"template\":\"Templates/Daily.md\"},\"format\":{\"enabled\":true,\"format\":\"{{VALUE}} ⏰ {{TIME}}\"},\"prepend\":false,\"appendLink\":false,\"task\":true,"
                + "\"insertAfter\":{\"enabled\":true,\"after\":\"#To-do\",\"insertAtEnd\":true,\"considerSubsections\":false,\"createIfNotFound\":true,\"createIfNotFoundLocation\":\"bottom\"},\"newLineCapture\":{\"enabled\":false,\"direction\":\"below\"},\"openFile\":false},"
                + "{\"id\":\"m\",\"name\":\"Inbox\",\"type\":\"Multi\",\"choices\":[{\"id\":\"i1\",\"name\":\"Idea\",\"type\":\"Capture\",\"captureTo\":\"Inbox.md\",\"captureToActiveFile\":false,\"createFileIfItDoesntExist\":{\"enabled\":true,\"createWithTemplate\":false,\"template\":\"\"},\"format\":{\"enabled\":true,\"format\":\"- {{DATE:YYYY-MM-DD HH:mm}} {{VALUE}}\\\\n\"},\"prepend\":true,\"task\":false,\"insertAfter\":{\"enabled\":false}}]},"
                + "{\"id\":\"tp\",\"name\":\"New note\",\"type\":\"Template\"},"
                + "{\"id\":\"f\",\"name\":\"Field\",\"type\":\"Capture\",\"captureTo\":\"x.md\",\"format\":{\"enabled\":true,\"format\":\"{{VALUE:who}} {{VALUE}}\"}}]}";
        List<Choice> cs = Choice.parseDataJson(data);
        for (Choice c : cs) System.out.println(c.label + " | " + c.type + " | blocker=" + c.directBlocker);
        Mem m = new Mem();
        String today = MomentFormat.format(MomentFormat.now(), "YYYY-MM-DD", "en");
        DirectCapture.Result r = DirectCapture.run(m, "en", cs.get(0), "Call the plumber {{DATE}}");
        System.out.println("1: written=" + r.written + " obs=" + r.needObsidian + " msg=" + r.message);
        m.writeText("Daily/" + today + ".md", "---\ntags: daily\n---\n# " + today + "\n\n#To-do\n- [ ] old task\n\n## Notes\nabc\n");
        r = DirectCapture.run(m, "en", cs.get(0), "Call the plumber {{DATE}}");
        System.out.println("2: " + r.message + "\n" + m.readText("Daily/" + today + ".md"));
        DirectCapture.run(m, "en", cs.get(1), "ý tưởng mới\ndòng hai");
        r = DirectCapture.run(m, "en", cs.get(1), "ý 2");
        System.out.println("3: " + r.message + "\n" + m.readText("Inbox.md"));
        Mem q = new Mem();
        q.writeText("Templates/Daily.md", "---\ncreated: {{date:YYYY-MM-DD}}\n---\n# {{title}}\n\n#To-do\n\n## Notes\n<% tp.file.cursor() %>\n");
        r = DirectCapture.run(q, "en", cs.get(0), "Quiet task", true);
        System.out.println("4 quiet: written=" + r.written + " msg=" + r.message + "\n" + q.readText("Daily/" + today + ".md"));
        r = DirectCapture.run(new Mem(), "en", cs.get(0), "No template file", true);
        System.out.println("5 quiet, no tpl: obs=" + r.needObsidian + " msg=" + r.message);
        System.out.println("URI: " + "obsidian://quickadd?vault=Notes&choice=" + java.net.URLEncoder.encode("Add a Task", "UTF-8"));
    }
}
