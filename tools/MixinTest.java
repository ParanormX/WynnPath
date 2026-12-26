import java.io.InputStream;
import java.lang.classfile.*;
import java.lang.classfile.attribute.*;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.*;
import java.util.stream.*;

/** Prüft jeden Mixin gegen die echten Klassen: Ziel, @Shadow-Felder und -Methoden mit Typ, Methoden und Aufrufstellen. */
public class MixinTest {
    static int problems;
    static int checked;

    static ClassModel read(String name) throws Exception {
        try (InputStream in = MixinTest.class.getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            return in == null ? null : ClassFile.of().parse(in.readAllBytes());
        }
    }

    static List<Annotation> notes(AttributedElement e) {
        List<Annotation> out = new ArrayList<>();
        e.findAttribute(Attributes.runtimeVisibleAnnotations()).ifPresent(a -> out.addAll(a.annotations()));
        e.findAttribute(Attributes.runtimeInvisibleAnnotations()).ifPresent(a -> out.addAll(a.annotations()));
        return out;
    }

    static Annotation note(AttributedElement e, String end) {
        return notes(e).stream().filter(a -> a.className().stringValue().endsWith("/" + end + ";")).findFirst().orElse(null);
    }

    static List<AnnotationValue> value(Annotation a, String name) {
        for (AnnotationElement e : a.elements()) {
            if (e.name().stringValue().equals(name)) return e.value() instanceof AnnotationValue.OfArray l ? l.values() : List.of(e.value());
        }
        return List.of();
    }

    static void check(boolean ok, String text) {
        checked++;
        if (!ok) {
            problems++;
            System.out.println("FEHLER " + text);
        }
    }

    public static void main(String[] args) throws Exception {
        String json;
        try (InputStream in = MixinTest.class.getResourceAsStream("/wynnpath.mixins.json")) {
            json = new String(in.readAllBytes(), "UTF-8");
        }
        var list = com.google.gson.JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("client");
        for (var entry : list) {
            String name = entry.getAsString();
            ClassModel mixin = read("de.wynnpfad.mixin." + name);
            check(mixin != null, name + ": Klasse fehlt");
            if (mixin == null) continue;
            Annotation head = note(mixin, "Mixin");
            List<String> targets = new ArrayList<>();
            for (AnnotationValue v : value(head, "value")) {
                String d = ((AnnotationValue.OfClass) v).className().stringValue();
                targets.add(d.substring(1, d.length() - 1));
            }
            for (AnnotationValue v : value(head, "targets")) targets.add(((AnnotationValue.OfString) v).stringValue().replace('.', '/'));
            check(!targets.isEmpty(), name + ": kein Ziel");
            for (String target : targets) test(name, mixin, target);
        }
        System.out.println("Mixins " + list.size() + ", geprüft " + checked);
        System.out.println("Teil Mixin, Fehler " + problems);
        System.exit(problems == 0 ? 0 : 1);
    }

    static void test(String name, ClassModel mixin, String target) throws Exception {
        ClassModel to = read(target);
        String at = name + " -> " + target.substring(target.lastIndexOf('/') + 1) + ": ";
        check(to != null, at + "Ziel fehlt");
        if (to == null) return;
        for (FieldModel f : mixin.fields()) {
            if (note(f, "Shadow") == null) continue;
            check(to.fields().stream().anyMatch(t -> t.fieldName().equals(f.fieldName()) && t.fieldType().equals(f.fieldType())
                    && t.flags().has(java.lang.reflect.AccessFlag.STATIC) == f.flags().has(java.lang.reflect.AccessFlag.STATIC)),
                    at + "Feld " + f.fieldName() + " " + f.fieldType());
        }
        for (MethodModel m : mixin.methods()) {
            if (note(m, "Shadow") != null) {
                check(to.methods().stream().anyMatch(t -> t.methodName().equals(m.methodName()) && t.methodType().equals(m.methodType())),
                        at + "Methode " + m.methodName() + m.methodType());
            }
            Annotation inject = note(m, "Inject");
            Annotation hook = inject != null ? inject : note(m, "Redirect");
            if (hook == null) continue;
            List<MethodModel> all = new ArrayList<>();
            for (AnnotationValue v : value(hook, "method")) {
                String wanted = ((AnnotationValue.OfString) v).stringValue();
                String plain = wanted.contains("(") ? wanted.substring(0, wanted.indexOf('(')) : wanted;
                List<MethodModel> hit = to.methods().stream().filter(t -> t.methodName().equalsString(plain)
                        && (plain.equals(wanted) || t.methodType().equalsString(wanted.substring(plain.length())))).toList();
                check(!hit.isEmpty(), at + "Methode " + wanted + " fehlt");
                if (hit.isEmpty()) continue;
                if (inject != null) {
                    // Parameter des Ziels, danach CallbackInfo
                    String mine = m.methodType().stringValue();
                    check(hit.stream().anyMatch(t -> {
                        String d = t.methodType().stringValue();
                        String in = d.substring(1, d.indexOf(')'));
                        return mine.startsWith("(" + in + "Lorg/spongepowered/") || mine.startsWith("(Lorg/spongepowered/");
                    }), at + "Parameter von " + wanted + " passen nicht: " + mine);
                }
                all.addAll(hit);
            }
            for (AnnotationValue a : value(hook, "at")) {
                Annotation point = ((AnnotationValue.OfAnnotation) a).annotation();
                if (!((AnnotationValue.OfString) value(point, "value").getFirst()).stringValue().equals("INVOKE")) continue;
                String call = ((AnnotationValue.OfString) value(point, "target").getFirst()).stringValue();
                check(all.stream().flatMap(t -> t.code().stream()).flatMap(c -> c.elementStream())
                        .anyMatch(i -> i instanceof InvokeInstruction c && ("L" + c.owner().asInternalName() + ";" + c.name().stringValue()
                                + c.type().stringValue()).equals(call)), at + "Aufruf fehlt: " + call);
            }
        }
    }
}
