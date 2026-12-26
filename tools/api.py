"""Zeigt Felder und Methoden einer Klasse aus Minecraft, Fabric, Wynntils oder der JAR-Bibliotheken.

Aufruf: python -X utf8 tools/api.py com.wynntils.models.raid.RaidModel [weitere Klassen]
"""
import sys,os,subprocess,tempfile
sys.path.insert(0,os.path.dirname(os.path.dirname(os.path.abspath(__file__)))); sys.dont_write_bytecode=True
import build
t=tempfile.mkdtemp()
cp=os.pathsep.join(build.classpath(t))
src='''
import java.lang.reflect.*;
public class Api{public static void main(String[] a)throws Exception{for(String n:a){try{Class<?> c=Class.forName(n,false,Api.class.getClassLoader());
System.out.println("## "+c.toGenericString()+" ext "+c.getGenericSuperclass());
if(c.isEnum()||true)for(Field f:c.getDeclaredFields())if(!f.isSynthetic())System.out.println("  F "+f.toGenericString().replace(n+".",""));
for(Constructor<?> f:c.getDeclaredConstructors())System.out.println("  C "+f.toGenericString());
for(Method f:c.getDeclaredMethods())if(!f.isSynthetic())System.out.println("  M "+f.toGenericString().replace(n+".",""));
}catch(Throwable e){System.out.println("!! "+n+" "+e);}}}}'''
p=os.path.join(t,'Api.java');open(p,'w').write(src)
subprocess.run([build.java_bin('javac'),'-d',t,p],check=True)
r=subprocess.run([build.java_bin('java'),'-cp',t+os.pathsep+cp,'Api']+sys.argv[1:],capture_output=True,text=True,encoding='utf8',errors='replace')
print(r.stdout.replace('java.lang.','').replace('java.util.',''),r.stderr[-1500:])
