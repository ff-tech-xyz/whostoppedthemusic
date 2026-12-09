import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.*;
import java.lang.classfile.attribute.RuntimeInvisibleAnnotationsAttribute;
import java.lang.classfile.attribute.RuntimeVisibleAnnotationsAttribute;
import java.lang.classfile.constantpool.*;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.reflect.AccessFlag;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

/**
 * Checks that a mod jar built against one Minecraft version still links against another.
 *
 * Run with Java 25:  java tools/LinkCheck.java --ref <jars built against> --target <jars to run on> --mod <mod jar>
 * (lists are comma separated; the game jar first, then loader/API jars)
 *
 * It reports, in plain words:
 *   MISSING CLASS    a game class the mod uses doesn't exist in the target version
 *   MISSING MEMBER   a game method/field the mod calls doesn't exist in the target version
 *   ACCESS CHANGED   a game method/field the mod uses became protected/private in the target
 *                    version, so the mod's class may no longer use it (IllegalAccessError)
 *   LOST OVERRIDE    the mod overrides a game method that the target version doesn't have,
 *                    so the game would silently never call the mod's code
 *   FINAL OVERRIDE   the mod overrides a game method that is final in the target version
 *   NOT IMPLEMENTED  the target version has an abstract method the mod's class doesn't provide
 *                    (mixin code included: it runs inside the game class)
 *   MIXIN ...        a mixin target, @Shadow/@Accessor/@Invoker member, injected method or
 *                    @At target that isn't in the target version
 *   MIXIN FORMAT     a @Redirect compiled in a form older loaders' MixinExtras can't read
 *   CONSTANT CHANGED the mod's source uses a game constant (e.g. InputConstants.KEY_M) whose
 *                    value differs in the target version. Java copies constants into the jar
 *                    as plain values, so the jar would use the wrong value there.
 *                    (Needs --sources <folders with the mod's .java files>.)
 *
 * Classes and methods annotated with a "VersionGated" annotation (any package) are skipped on
 * purpose: they only matter on some versions. Mixin hooks with require = 0 are optional too.
 */
public final class LinkCheck {
    record Member(String name, String desc) {}

    static final class Index {
        final Map<String, byte[]> bytes = new HashMap<>();
        final Map<String, ClassModel> models = new HashMap<>();
        final boolean jdk;

        Index(List<Path> jars, boolean jdk) throws IOException {
            this.jdk = jdk;
            for (Path jar : jars) {
                try (var zip = new ZipFile(jar.toFile())) {
                    var entries = zip.entries();
                    while (entries.hasMoreElements()) {
                        var e = entries.nextElement();
                        String n = e.getName();
                        if (!n.endsWith(".class") || n.startsWith("META-INF/")) continue;
                        String cls = n.substring(0, n.length() - 6);
                        if (bytes.containsKey(cls)) continue;
                        try (InputStream in = zip.getInputStream(e)) { bytes.put(cls, in.readAllBytes()); }
                    }
                }
            }
        }

        ClassModel get(String cls) {
            if (models.containsKey(cls)) return models.get(cls);
            byte[] b = bytes.get(cls);
            if (b == null && jdk) {
                try (InputStream in = ClassLoader.getSystemResourceAsStream(cls + ".class")) {
                    if (in != null) b = in.readAllBytes();
                } catch (IOException ignored) {}
            }
            ClassModel m = b == null ? null : ClassFile.of().parse(b);
            models.put(cls, m);
            return m;
        }

        boolean has(String cls) { return get(cls) != null; }

        /** All classes in the hierarchy (self first), resolving across mod + this index. */
        List<ClassModel> hierarchy(String cls, Index mod) {
            var out = new ArrayList<ClassModel>();
            var seen = new HashSet<String>();
            var queue = new ArrayDeque<String>();
            queue.add(cls);
            while (!queue.isEmpty()) {
                String c = queue.poll();
                if (!seen.add(c)) continue;
                ClassModel m = mod.get(c);
                if (m == null) m = get(c);
                if (m == null) continue;
                out.add(m);
                m.superclass().ifPresent(s -> queue.add(s.asInternalName()));
                for (var i : m.interfaces()) queue.add(i.asInternalName());
            }
            return out;
        }

        boolean hasMethod(String owner, String name, String desc, Index mod) {
            for (var m : hierarchy(owner, mod))
                for (var mm : m.methods())
                    if (mm.methodName().equalsString(name) && mm.methodType().equalsString(desc)) return true;
            return false;
        }

        boolean hasField(String owner, String name, String desc, Index mod) {
            for (var m : hierarchy(owner, mod))
                for (var f : m.fields())
                    if (f.fieldName().equalsString(name) && (desc == null || f.fieldType().equalsString(desc))) return true;
            return false;
        }

        boolean hasMethodNamed(String owner, String name) {
            var m = get(owner);
            if (m == null) return false;
            for (var mm : m.methods()) if (mm.methodName().equalsString(name)) return true;
            return false;
        }
    }

    static Index mod, ref, target;
    static final Set<String> problems = new TreeSet<>();

    public static void main(String[] args) throws Exception {
        List<Path> refJars = List.of(), targetJars = List.of(), modJars = List.of(), sources = List.of();
        for (int i = 0; i < args.length; i += 2) {
            var list = Arrays.stream(args[i + 1].split(",")).map(Path::of).toList();
            switch (args[i]) {
                case "--ref" -> refJars = list;
                case "--target" -> targetJars = list;
                case "--mod" -> modJars = list;
                case "--sources" -> sources = list;
                default -> throw new IllegalArgumentException(args[i]);
            }
        }
        mod = new Index(modJars, false);
        ref = new Index(refJars, true);
        target = new Index(targetJars, true);

        for (String cls : new TreeSet<>(mod.bytes.keySet())) {
            ClassModel m = mod.get(cls);
            if (annotated(m, "VersionGated")) continue;
            if (annotated(m, "org/spongepowered/asm/mixin/Mixin")) checkMixin(cls, m);
            else checkClass(cls, m);
        }
        checkConstants(sources);
        problems.forEach(System.out::println);
        System.out.println(problems.isEmpty() ? "OK: no problems found" : problems.size() + " problem(s)");
        System.exit(problems.isEmpty() ? 0 : 1);
    }

    static boolean isGame(String cls) {
        return !mod.bytes.containsKey(cls) && ref.bytes.containsKey(cls);
    }

    static String simple(String cls) { return cls.replace('/', '.'); }

    static void checkClass(String cls, ClassModel m) {
        // 1. Every game class and member the mod refers to.
        checkReferences(cls, m, true);
        // 2. Overrides and abstract methods, only for classes extending game types.
        checkOverrides(cls, m);
    }

    /**
     * Every game class and member the class refers to. Mixins too: their code is copied into
     * the game class, so a call to a missing method fails there just the same. (Access isn't
     * checked for mixins: inside the target class, its protected and private members are fine.)
     */
    static void checkReferences(String cls, ClassModel m, boolean access) {
        String where = simple(cls);
        for (PoolEntry e : m.constantPool()) {
            if (e instanceof ClassEntry ce) {
                String c = ce.asInternalName();
                while (c.startsWith("[")) c = c.substring(1);
                if (c.startsWith("L") && c.endsWith(";")) c = c.substring(1, c.length() - 1);
                if (isGame(c) && !target.has(c)) problems.add("MISSING CLASS   " + simple(c) + "  (used by " + where + ")");
            } else if (e instanceof MemberRefEntry mr) {
                String owner = mr.owner().asInternalName();
                if (owner.startsWith("[")) continue;
                String name = mr.name().stringValue(), desc = mr.type().stringValue();
                boolean method = !(mr instanceof FieldRefEntry);
                boolean inRef = method ? ref.hasMethod(owner, name, desc, mod) : ref.hasField(owner, name, desc, mod);
                if (!inRef) continue; // mod's own member or JDK quirk; javac already checked these
                if (declaredByMod(owner, name, desc, method)) continue;
                boolean inTarget = method ? target.hasMethod(owner, name, desc, mod) : target.hasField(owner, name, desc, mod);
                if (!inTarget) problems.add("MISSING MEMBER  " + simple(owner) + "." + name + (method ? desc : " : " + desc) + "  (used by " + where + ")");
                else if (access && accessible(ref, cls, owner, name, desc, method) && !accessible(target, cls, owner, name, desc, method))
                    problems.add("ACCESS CHANGED  " + simple(owner) + "." + name + (method ? desc : " : " + desc)
                            + " is no longer usable from " + where + " (it became " + access(target, owner, name, desc, method) + ")");
            }
        }
    }

    static void checkOverrides(String cls, ClassModel m) {
        String where = simple(cls);
        boolean extendsGame = ref.hierarchy(cls, mod).stream().skip(1).anyMatch(c -> isGame(c.thisClass().asInternalName()));
        if (!extendsGame) return;
        for (var mm : m.methods()) {
            if (mm.flags().has(AccessFlag.STATIC) || mm.flags().has(AccessFlag.PRIVATE)) continue;
            String name = mm.methodName().stringValue(), desc = mm.methodType().stringValue();
            if (name.startsWith("<")) continue;
            // Checked even for VersionGated methods: the class doesn't load at all if this happens.
            if (!gameSuperFinal(ref, cls, name, desc) && gameSuperFinal(target, cls, name, desc))
                problems.add("FINAL OVERRIDE  " + where + "." + name + desc + "  (final in the target version, so the class won't load)");
            if (annotations(mm.attributes()).stream().anyMatch(a -> stripL(a.className().stringValue()).endsWith("VersionGated"))) continue;
            if (gameSuperHas(ref, cls, name, desc) && !gameSuperHas(target, cls, name, desc))
                problems.add("LOST OVERRIDE   " + where + "." + name + desc + "  (the target version never calls it)");
        }
        if (!m.flags().has(AccessFlag.ABSTRACT) && !m.flags().has(AccessFlag.INTERFACE)) {
            for (var c : target.hierarchy(cls, mod)) {
                for (var mm : c.methods()) {
                    if (!mm.flags().has(AccessFlag.ABSTRACT)) continue;
                    String name = mm.methodName().stringValue(), desc = mm.methodType().stringValue();
                    if (!implemented(cls, name, desc))
                        problems.add("NOT IMPLEMENTED " + where + " lacks " + simple(c.thisClass().asInternalName()) + "." + name + desc);
                }
            }
        }
    }

    static boolean declaredByMod(String owner, String name, String desc, boolean method) {
        for (var c : ref.hierarchy(owner, mod)) {
            if (!mod.bytes.containsKey(c.thisClass().asInternalName())) continue;
            if (method) { for (var mm : c.methods()) if (mm.methodName().equalsString(name) && mm.methodType().equalsString(desc)) return true; }
            else for (var f : c.fields()) if (f.fieldName().equalsString(name) && f.fieldType().equalsString(desc)) return true;
        }
        return false;
    }

    /** The game class's declaration of a member (first in the hierarchy), or null. */
    static AccessFlags declaration(Index idx, String owner, String name, String desc, boolean method) {
        for (var c : idx.hierarchy(owner, mod)) {
            if (mod.bytes.containsKey(c.thisClass().asInternalName())) continue;
            if (method) { for (var mm : c.methods()) if (mm.methodName().equalsString(name) && mm.methodType().equalsString(desc)) return mm.flags(); }
            else for (var f : c.fields()) if (f.fieldName().equalsString(name) && f.fieldType().equalsString(desc)) return f.flags();
        }
        return null;
    }

    static String declaringClass(Index idx, String owner, String name, String desc, boolean method) {
        for (var c : idx.hierarchy(owner, mod)) {
            if (mod.bytes.containsKey(c.thisClass().asInternalName())) continue;
            if (method) { for (var mm : c.methods()) if (mm.methodName().equalsString(name) && mm.methodType().equalsString(desc)) return c.thisClass().asInternalName(); }
            else for (var f : c.fields()) if (f.fieldName().equalsString(name) && f.fieldType().equalsString(desc)) return c.thisClass().asInternalName();
        }
        return null;
    }

    /** Whether the mod class {@code cls} may use the game member under the JVM's access rules (approximately). */
    static boolean accessible(Index idx, String cls, String owner, String name, String desc, boolean method) {
        var flags = declaration(idx, owner, name, desc, method);
        if (flags == null || flags.has(AccessFlag.PUBLIC)) return true;
        if (flags.has(AccessFlag.PRIVATE)) return false;
        String declarer = declaringClass(idx, owner, name, desc, method);
        if (flags.has(AccessFlag.PROTECTED) && inHierarchy(idx, cls, declarer)) {
            // An instance member also needs the object to be this class (or a subclass): a Button
            // subclass can't read the protected field of just any AbstractWidget.
            if (flags.has(AccessFlag.STATIC) || inHierarchy(idx, owner, cls)) return true;
        }
        return pkg(declarer).equals(pkg(cls));
    }

    static boolean inHierarchy(Index idx, String cls, String ancestor) {
        return idx.hierarchy(cls, mod).stream().anyMatch(c -> c.thisClass().asInternalName().equals(ancestor));
    }

    static String access(Index idx, String owner, String name, String desc, boolean method) {
        var flags = declaration(idx, owner, name, desc, method);
        return flags == null ? "missing" : flags.has(AccessFlag.PRIVATE) ? "private" : flags.has(AccessFlag.PROTECTED) ? "protected" : "package-private";
    }

    static String pkg(String cls) { return cls.substring(0, Math.max(0, cls.lastIndexOf('/'))); }

    static boolean gameSuperHas(Index idx, String cls, String name, String desc) {
        for (var c : idx.hierarchy(cls, mod)) {
            if (mod.bytes.containsKey(c.thisClass().asInternalName())) continue;
            for (var mm : c.methods())
                if (mm.methodName().equalsString(name) && mm.methodType().equalsString(desc)
                        && !mm.flags().has(AccessFlag.STATIC) && !mm.flags().has(AccessFlag.PRIVATE)) return true;
        }
        return false;
    }

    static boolean gameSuperFinal(Index idx, String cls, String name, String desc) {
        for (var c : idx.hierarchy(cls, mod)) {
            if (mod.bytes.containsKey(c.thisClass().asInternalName())) continue;
            for (var mm : c.methods())
                if (mm.methodName().equalsString(name) && mm.methodType().equalsString(desc)
                        && mm.flags().has(AccessFlag.FINAL) && !mm.flags().has(AccessFlag.PRIVATE)) return true;
        }
        return false;
    }

    static boolean implemented(String cls, String name, String desc) {
        for (var c : target.hierarchy(cls, mod))
            for (var mm : c.methods())
                if (mm.methodName().equalsString(name) && mm.methodType().equalsString(desc) && !mm.flags().has(AccessFlag.ABSTRACT)) return true;
        return false;
    }

    // ---------- constants copied into the jar ----------

    static final java.util.regex.Pattern CONSTANT_USE =
            java.util.regex.Pattern.compile("\\b([A-Z][A-Za-z0-9_]*)\\.([A-Z][A-Z0-9_]*)\\b");

    static void checkConstants(List<Path> sources) throws IOException {
        if (sources.isEmpty()) return;
        // Simple class name -> game classes with that name (nested classes use their own simple name).
        Map<String, List<String>> bySimpleName = new HashMap<>();
        for (String cls : ref.bytes.keySet()) {
            String simple = cls.substring(Math.max(cls.lastIndexOf('/'), cls.lastIndexOf('$')) + 1);
            bySimpleName.computeIfAbsent(simple, k -> new ArrayList<>()).add(cls);
        }
        for (Path root : sources) {
            if (!Files.isDirectory(root)) continue;
            try (var files = Files.walk(root)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    // Comments don't count (they often name the constants on purpose).
                    String code = Files.readString(file).replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("//[^\\n]*", " ");
                    var matcher = CONSTANT_USE.matcher(code);
                    while (matcher.find()) {
                        for (String cls : bySimpleName.getOrDefault(matcher.group(1), List.of())) {
                            Object before = constant(ref, cls, matcher.group(2));
                            if (before == null) continue;
                            Object after = constant(target, cls, matcher.group(2));
                            if (!before.equals(after))
                                problems.add("CONSTANT CHANGED " + simple(cls) + "." + matcher.group(2) + " is " + before
                                        + " when built but " + (after == null ? "missing" : after) + " here  (used in " + file.getFileName() + ")");
                        }
                    }
                }
            }
        }
    }

    static Object constant(Index idx, String cls, String field) {
        ClassModel m = idx.get(cls);
        if (m == null) return null;
        for (var f : m.fields()) {
            if (!f.fieldName().equalsString(field)) continue;
            for (var at : f.attributes())
                if (at instanceof java.lang.classfile.attribute.ConstantValueAttribute cv) return cv.constant().constantValue();
        }
        return null;
    }

    // ---------- mixins ----------

    static void checkMixin(String cls, ClassModel m) {
        String where = simple(cls);
        checkReferences(cls, m, false);
        var mixin = annotation(m, "org/spongepowered/asm/mixin/Mixin");
        List<String> targets = new ArrayList<>();
        for (var el : mixin.elements()) {
            if (el.name().equalsString("value") && el.value() instanceof AnnotationValue.OfArray arr)
                for (var v : arr.values()) if (v instanceof AnnotationValue.OfClass oc) targets.add(stripL(oc.className().stringValue()));
            if (el.name().equalsString("targets") && el.value() instanceof AnnotationValue.OfArray arr)
                for (var v : arr.values()) if (v instanceof AnnotationValue.OfString s) targets.add(s.stringValue().replace('.', '/'));
        }
        for (String t : targets) {
            if (!target.has(t)) { problems.add("MIXIN TARGET    " + simple(t) + " is missing  (" + where + ")"); continue; }
            ClassModel tm = target.get(t);
            for (var f : m.fields()) {
                if (annotatedMember(f.attributes(), "org/spongepowered/asm/mixin/Shadow") != null
                        && !target.hasField(t, f.fieldName().stringValue(), f.fieldType().stringValue(), mod))
                    problems.add("MIXIN SHADOW    " + simple(t) + "." + f.fieldName() + " : " + f.fieldType() + "  (" + where + ")");
            }
            for (var mm : m.methods()) {
                String name = mm.methodName().stringValue(), desc = mm.methodType().stringValue();
                var attrs = mm.attributes();
                if (annotatedMember(attrs, "org/spongepowered/asm/mixin/Shadow") != null && !target.hasMethod(t, name, desc, mod))
                    problems.add("MIXIN SHADOW    " + simple(t) + "." + name + desc + "  (" + where + ")");
                var acc = annotatedMember(attrs, "org/spongepowered/asm/mixin/gen/Accessor");
                if (acc != null) {
                    String field = stringValue(acc, "value");
                    var md = mm.methodTypeSymbol();
                    String type = md.parameterCount() == 0 ? md.returnType().descriptorString() : md.parameterType(0).descriptorString();
                    if (!target.hasField(t, field, type, mod))
                        problems.add("MIXIN ACCESSOR  " + simple(t) + "." + field + " : " + type + "  (" + where + ")");
                }
                var inv = annotatedMember(attrs, "org/spongepowered/asm/mixin/gen/Invoker");
                if (inv != null && !target.hasMethod(t, stringValue(inv, "value"), desc, mod))
                    problems.add("MIXIN INVOKER   " + simple(t) + "." + stringValue(inv, "value") + desc + "  (" + where + ")");
                var redirect = annotatedMember(attrs, "org/spongepowered/asm/mixin/injection/Redirect");
                if (redirect != null)
                    for (var el : redirect.elements())
                        if (el.name().equalsString("at") && el.value() instanceof AnnotationValue.OfArray)
                            problems.add("MIXIN FORMAT    " + where + "." + name + ": @Redirect 'at' was compiled as an array (Mixin 0.17.4+);"
                                    + " NeoForge 26.1's MixinExtras 0.5.3 crashes on it. Compile against Mixin 0.17.3.");
                for (String inj : List.of("Inject", "Redirect", "ModifyArg", "ModifyVariable", "ModifyConstant")) {
                    var a = annotatedMember(attrs, "org/spongepowered/asm/mixin/injection/" + inj);
                    if (a != null) checkInjector(t, tm, a, where + "." + name);
                }
                for (String inj : List.of("WrapOperation", "ModifyExpressionValue", "WrapWithCondition", "ModifyReturnValue")) {
                    var a = annotatedMember(attrs, "com/llamalad7/mixinextras/injector/" + inj);
                    if (a == null) a = annotatedMember(attrs, "com/llamalad7/mixinextras/injector/wrapoperation/" + inj);
                    if (a != null) checkInjector(t, tm, a, where + "." + name);
                }
            }
        }
    }

    static void checkInjector(String t, ClassModel tm, Annotation a, String where) {
        // require = 0 marks a hook that is optional on purpose (only some versions have the spot).
        for (var el : a.elements())
            if (el.name().equalsString("require") && el.value() instanceof AnnotationValue.OfInt i && i.intValue() == 0) return;
        List<String> methods = strings(a, "method");
        List<Annotation> ats = new ArrayList<>();
        for (var el : a.elements()) {
            if (!el.name().equalsString("at")) continue;
            if (el.value() instanceof AnnotationValue.OfAnnotation oa) ats.add(oa.annotation());
            if (el.value() instanceof AnnotationValue.OfArray arr)
                for (var v : arr.values()) if (v instanceof AnnotationValue.OfAnnotation oa) ats.add(oa.annotation());
        }
        for (String spec : methods) {
            String name = spec, desc = null;
            int p = spec.indexOf('(');
            if (p >= 0) { name = spec.substring(0, p); desc = spec.substring(p); }
            List<MethodModel> found = new ArrayList<>();
            for (var mm : tm.methods())
                if (mm.methodName().equalsString(name) && (desc == null || mm.methodType().equalsString(desc))) found.add(mm);
            if (found.isEmpty()) { problems.add("MIXIN METHOD    " + simple(t) + "." + spec + " is missing  (" + where + ")"); continue; }
            for (var at : ats) {
                String kind = stringValue(at, "value");
                String tgt = stringValue(at, "target");
                if (tgt == null || !(kind.equals("INVOKE") || kind.equals("FIELD") || kind.startsWith("INVOKE_"))) continue;
                boolean hit = false;
                for (var mm : found) if (mm.code().isPresent() && codeHits(mm.code().get(), tgt)) hit = true;
                if (!hit) problems.add("MIXIN AT        " + simple(t) + "." + spec + " no longer contains " + tgt + "  (" + where + ")");
            }
        }
    }

    static boolean codeHits(CodeModel code, String tgt) {
        // tgt: Lowner;name(desc)ret   or   Lowner;name:Ltype;
        int semi = tgt.indexOf(';');
        String owner = tgt.substring(1, semi);
        String rest = tgt.substring(semi + 1);
        boolean field = rest.contains(":");
        String name = field ? rest.substring(0, rest.indexOf(':')) : rest.substring(0, rest.indexOf('('));
        String desc = field ? rest.substring(rest.indexOf(':') + 1) : rest.substring(rest.indexOf('('));
        for (var el : code) {
            if (!field && el instanceof InvokeInstruction ii && ii.owner().asInternalName().equals(owner)
                    && ii.name().equalsString(name) && ii.type().equalsString(desc)) return true;
            if (field && el instanceof FieldInstruction fi && fi.owner().asInternalName().equals(owner)
                    && fi.name().equalsString(name) && fi.type().equalsString(desc)) return true;
        }
        return false;
    }

    // ---------- annotation helpers ----------

    static List<Annotation> annotations(List<? extends Attribute<?>> attrs) {
        var out = new ArrayList<Annotation>();
        for (var at : attrs) {
            if (at instanceof RuntimeInvisibleAnnotationsAttribute ra) out.addAll(ra.annotations());
            if (at instanceof RuntimeVisibleAnnotationsAttribute ra) out.addAll(ra.annotations());
        }
        return out;
    }

    static boolean annotated(ClassModel m, String suffix) {
        for (var a : annotations(m.attributes())) if (stripL(a.className().stringValue()).endsWith(suffix)) return true;
        return false;
    }

    static Annotation annotation(ClassModel m, String type) {
        for (var a : annotations(m.attributes())) if (stripL(a.className().stringValue()).equals(type)) return a;
        return null;
    }

    static Annotation annotatedMember(List<? extends Attribute<?>> attrs, String type) {
        for (var a : annotations(attrs)) if (stripL(a.className().stringValue()).equals(type)) return a;
        return null;
    }

    static String stringValue(Annotation a, String key) {
        for (var el : a.elements())
            if (el.name().equalsString(key)) {
                if (el.value() instanceof AnnotationValue.OfString s) return s.stringValue();
                if (el.value() instanceof AnnotationValue.OfEnum e) return e.constantName().stringValue();
            }
        return null;
    }

    static List<String> strings(Annotation a, String key) {
        var out = new ArrayList<String>();
        for (var el : a.elements()) {
            if (!el.name().equalsString(key)) continue;
            if (el.value() instanceof AnnotationValue.OfString s) out.add(s.stringValue());
            if (el.value() instanceof AnnotationValue.OfArray arr)
                for (var v : arr.values()) if (v instanceof AnnotationValue.OfString s) out.add(s.stringValue());
        }
        return out;
    }

    static String stripL(String s) { return s.startsWith("L") && s.endsWith(";") ? s.substring(1, s.length() - 1) : s; }
}
