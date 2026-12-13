package vn.ct.quickcapture;
import org.json.*; import java.nio.file.*; import java.time.*;
public class MomentTest { public static void main(String[] a) throws Exception {
 JSONArray arr = new JSONArray(new String(Files.readAllBytes(Paths.get(a[0])),"UTF-8")); int bad=0;
 for (int i=0;i<arr.length();i++){ JSONArray r=arr.getJSONArray(i);
  ZonedDateTime t = LocalDateTime.parse(r.getString(1)).atZone(ZoneId.systemDefault());
  String got = MomentFormat.format(t, r.getString(2), r.getString(0));
  if(!got.equals(r.getString(3))){ bad++; System.out.println(r+" got="+got);} }
 System.out.println("n="+arr.length()+" bad="+bad);}}
