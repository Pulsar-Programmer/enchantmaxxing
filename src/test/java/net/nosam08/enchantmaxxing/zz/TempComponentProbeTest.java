package net.nosam08.enchantmaxxing.zz;

import static org.junit.jupiter.api.Assertions.fail;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.JarURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.jar.JarFile;

import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;

/** TEMPORARY: finds how 26.4 binds default item components, so tests can build ItemStacks. Removed next commit. */
class TempComponentProbeTest {
    @Test
    void probe() throws Exception {
        var out = new StringBuilder("\n=== PROBE ===\n");
        var names = new TreeSet<String>();
        for (Method m : Holder.Reference.class.getDeclaredMethods()) {
            var n = m.getName().toLowerCase();
            if (n.contains("bind") || n.contains("compon")) {
                names.add(m.getName());
                out.append("Holder.Reference#").append(m).append('\n');
            }
        }
        var url = Holder.class.getResource("Holder.class");
        out.append("url=").append(url).append('\n');
        var conn = (JarURLConnection) url.openConnection();
        var needles = new ArrayList<String>();
        for (var n : names) if (n.toLowerCase().contains("bind")) needles.add(n);
        var hits = new TreeSet<String>();
        var initClasses = new TreeSet<String>();
        try (JarFile jar = new JarFile(conn.getJarFileURL().getPath())) {
            var en = jar.entries();
            while (en.hasMoreElements()) {
                var e = en.nextElement();
                var name = e.getName();
                if (!name.endsWith(".class") || !name.startsWith("net/minecraft/")) continue;
                if (name.contains("ComponentInitializer") || name.contains("DataComponentInit")) initClasses.add(name);
                var bytes = new String(jar.getInputStream(e).readAllBytes(), StandardCharsets.ISO_8859_1);
                for (var nd : needles) if (bytes.contains(nd)) hits.add(name + " <- " + nd);
            }
        }
        out.append("callers:\n");
        for (var h : hits) out.append("  ").append(h).append('\n');
        out.append("initializer classes:\n");
        for (var c : initClasses) out.append("  ").append(c).append('\n');
        var dump = new TreeSet<String>();
        for (var h : hits) dump.add(h.substring(0, h.indexOf(".class")).replace('/', '.'));
        for (var c : initClasses) dump.add(c.substring(0, c.length() - 6).replace('/', '.'));
        for (var cn : dump) {
            try {
                var cls = Class.forName(cn, false, Holder.class.getClassLoader());
                out.append("--- ").append(cn).append('\n');
                List<Method> ms = Arrays.asList(cls.getDeclaredMethods());
                for (var m : ms) {
                    if (cn.contains("Initializer") || m.getName().toLowerCase().contains("bind")
                        || m.getName().toLowerCase().contains("compon") || Modifier.isStatic(m.getModifiers()) && ms.size() < 40) {
                        out.append("    ").append(m).append('\n');
                    }
                }
            } catch (Throwable t) {
                out.append("--- ").append(cn).append(" (").append(t).append(")\n");
            }
        }
        fail(out.toString());
    }
}
