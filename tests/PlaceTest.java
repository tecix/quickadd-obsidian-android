package vn.ct.quickcapture;
import org.json.*;
import java.nio.file.*;
public class PlaceTest {
  public static void main(String[] a) throws Exception {
    JSONArray cases = new JSONArray(new String(Files.readAllBytes(Paths.get(a[0])), "UTF-8"));
    JSONArray exp = new JSONArray(new String(Files.readAllBytes(Paths.get(a[1])), "UTF-8"));
    int bad = 0;
    for (int i = 0; i < cases.length(); i++) {
      JSONObject c = cases.getJSONObject(i);
      JSONObject ch = c.getJSONObject("choice");
      String target = c.isNull("target") ? null : c.getString("target");
      String[] r = DirectCapture.place(c.getString("file"), c.getString("payload"), ch, target, ch.optBoolean("task"));
      String got = r[0] == null ? "ERROR" : r[0];
      String want = exp.getString(i);
      if (!got.equals(want)) {
        if (bad < 8) System.out.println("MISMATCH " + i + " " + c + "\n want=" + JSONObject.quote(want) + "\n got =" + JSONObject.quote(got));
        bad++;
      }
    }
    System.out.println("cases=" + cases.length() + " mismatches=" + bad);
  }
}
