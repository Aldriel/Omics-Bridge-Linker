package com.bioinfo.omicsbridge.desktop.i18n;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bioinfo.omicsbridge.desktop.AppInfo;
import com.bioinfo.omicsbridge.model.Language;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;

class MessagesTest {

    @Test
    void bothLanguagesShareTheirKeys() {
        Messages french = Messages.of(Language.FR);
        Messages english = Messages.of(null);
        assertEquals(Language.EN, english.language());
        assertEquals(french.keys(), english.keys());
        assertTrue(french.guide().contains("simulé"));
        assertTrue(english.guide().contains("simulated"));
        assertEquals("!missing!", english.get("missing"));
        assertEquals(english.get("help.title"), english.read("missing.txt"));
        assertTrue(AppInfo.version().contains("0.1.0"));
        assertEquals("support@metabolix.ca", AppInfo.CONTACT_EMAIL);
    }

    @Test
    void anUnreadableGuideFallsBackToTheHelpTitle() throws Exception {
        byte[] bytes;
        try (InputStream in = Messages.class.getResourceAsStream("Messages.class")) {
            bytes = in.readAllBytes();
        }
        ClassLoader loader =
                new ClassLoader(Messages.class.getClassLoader()) {
                    @Override
                    protected Class<?> loadClass(String name, boolean resolve)
                            throws ClassNotFoundException {
                        if (!name.equals(Messages.class.getName())) {
                            return super.loadClass(name, resolve);
                        }
                        synchronized (getClassLoadingLock(name)) {
                            Class<?> loaded = findLoadedClass(name);
                            if (loaded == null) {
                                loaded = defineClass(name, bytes, 0, bytes.length);
                            }
                            if (resolve) {
                                resolveClass(loaded);
                            }
                            return loaded;
                        }
                    }

                    @Override
                    public InputStream getResourceAsStream(String name) {
                        if (name.contains("/help/guide_")) {
                            return new InputStream() {
                                @Override
                                public int read() throws IOException {
                                    throw new IOException("unreadable");
                                }
                            };
                        }
                        return super.getResourceAsStream(name);
                    }
                };
        Class<?> type = loader.loadClass(Messages.class.getName());
        Object messages = type.getMethod("of", Language.class).invoke(null, Language.EN);
        assertEquals("Omics-Bridge Linker", type.getMethod("guide").invoke(messages));
    }
}
