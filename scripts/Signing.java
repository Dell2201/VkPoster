import java.nio.file.*;
import java.security.SecureRandom;
import java.util.*;
class Signing {
 static void keytool(String password, String... args) throws Exception {
  var cmd = new ArrayList<String>();
  cmd.add(System.getProperty("java.home") + "/bin/keytool" + (java.io.File.separatorChar == '\\' ? ".exe" : ""));
  cmd.addAll(List.of("-keystore","keystore.jks","-alias","poster","-storepass:env","POSTER_SIGN"));
  cmd.addAll(List.of(args));
  var pb = new ProcessBuilder(cmd).inheritIO();
  pb.environment().put("POSTER_SIGN", password);
  if (pb.start().waitFor()!=0) throw new Exception("keytool failed");
 }
 public static void main(String[] args) throws Exception {
  var props=Path.of("keystore.properties"); var key=Path.of("keystore.jks");
  if(Files.exists(props)!=Files.exists(key)) throw new Exception("Restore both signing files from backup");
  if(!Files.exists(key)) {
   byte[] bytes=new byte[32]; new SecureRandom().nextBytes(bytes);
   String pass=HexFormat.of().formatHex(bytes);
   Files.writeString(props,"storeFile=keystore.jks\nkeyAlias=poster\nstorePassword="+pass+"\nkeyPassword="+pass+"\n",StandardOpenOption.CREATE_NEW);
   keytool(pass,"-genkeypair","-storetype","PKCS12","-keyalg","RSA","-keysize","3072","-validity","10000","-dname","CN=Poster 48, C=RU");
  }
  var p=new Properties(); try(var in=Files.newInputStream(props)){p.load(in);}
  keytool(p.getProperty("storePassword"),"-list","-v");
 }
}
