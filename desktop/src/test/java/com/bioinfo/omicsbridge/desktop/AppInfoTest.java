package com.bioinfo.omicsbridge.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

class AppInfoTest {

    @Test
    void aMissingVersionFileFallsBackToDev() throws Exception {
        assertTrue(AppInfo.version().contains("0.1.0"));
        Path file = versionFile();
        Path hidden = file.resolveSibling("app.properties.hidden");
        Files.move(file, hidden);
        try {
            assertEquals("dev", readVersion());
        } finally {
            Files.move(hidden, file);
        }
    }

    @Test
    void anUnreadableVersionFileIsWrapped() throws Exception {
        Class<?> type = isolated();
        ExceptionInInitializerError error =
                assertThrows(
                        ExceptionInInitializerError.class,
                        () -> type.getMethod("version").invoke(null));
        UncheckedIOException wrapped =
                assertInstanceOf(UncheckedIOException.class, error.getCause());
        assertEquals("unreadable", wrapped.getCause().getMessage());
    }

    private static Path versionFile() throws Exception {
        URI uri = AppInfo.class.getResource("app.properties").toURI();
        return Path.of(uri);
    }

    private static Object readVersion() throws Exception {
        Method method = AppInfo.class.getDeclaredMethod("readVersion");
        method.setAccessible(true);
        return method.invoke(null);
    }

    private static Class<?> isolated() throws IOException {
        byte[] bytes;
        try (InputStream in = AppInfo.class.getResourceAsStream("AppInfo.class")) {
            bytes = in.readAllBytes();
        }
        ClassLoader loader =
                new ClassLoader(AppInfo.class.getClassLoader()) {
                    @Override
                    protected Class<?> loadClass(String name, boolean resolve)
                            throws ClassNotFoundException {
                        if (!name.equals(AppInfo.class.getName())) {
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
                        if (name.endsWith("app.properties")) {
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
        try {
            return loader.loadClass(AppInfo.class.getName());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
