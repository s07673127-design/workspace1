package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.channels.NonWritableChannelException;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystem;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.spi.FileSystemProvider;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import sun.misc.Unsafe;

/**
 * A mod inside another mod is kept in memory as a whole, and often two or three times: once for each way Forge opened it.
 * This writes each of them to a file once and lets Java read from there. The game sees the same files at the same places.
 */
public final class NestedJars {
    private static final String ZIP = "jdk.nio.zipfs.ZipFileSystem";
    private static final String IN_MEMORY = "jdk.nio.zipfs.ByteArrayChannel";
    /** Somebody may be in the middle of a read from the memory. */
    private static final long LATER_MILLIS = 60_000L;
    private static final int LEAST_BYTES = 64 << 10;

    private final Unsafe unsafe;
    private final MethodHandles.Lookup lookup;
    private final Path folder;
    private final Map<String, FromFile> files = new HashMap<>();
    private final List<Object> emptied = new ArrayList<>();
    private long bytes;

    private NestedJars(Path folder) throws ReflectiveOperationException {
        Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        this.unsafe = (Unsafe) field.get(null);
        Field all = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
        this.lookup = (MethodHandles.Lookup) unsafe.getObject(unsafe.staticFieldBase(all), unsafe.staticFieldOffset(all));
        this.folder = folder;
    }

    /** In the background, once a world runs and everything has been loaded. */
    public static void start() {
        Thread thread = new Thread(() -> {
            try {
                NestedJars jars = new NestedJars(FMLPaths.GAMEDIR.get().resolve("modpackoptimizer-cache"));
                jars.run(roots());
                Thread.sleep(LATER_MILLIS);
                jars.forget();
                ModpackOptimizer.LOG.info("{} MB of mods inside of mods are read from {} files instead of memory", jars.bytes >> 20, jars.files.size());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError e) {
                // Another kind of Java: everything stays as it is.
                ModpackOptimizer.LOG.info("Mods inside of mods stay in memory: {}", e.toString());
            }
        }, "Modpack Optimizer nested jars");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private static List<Object> roots() {
        List<Object> roots = new ArrayList<>();
        ModList.get().getModFiles().forEach(info -> roots.add(info.getFile().getSecureJar().getRootPath().getFileSystem()));
        roots.addAll(FileSystemProvider.installedProviders());
        return roots;
    }

    /** For tests: one file system of a jar in memory. */
    public static long move(FileSystem system, Path folder) throws ReflectiveOperationException, IOException {
        NestedJars jars = new NestedJars(folder);
        jars.run(List.of(system));
        jars.forget();
        return jars.bytes;
    }

    private void run(List<Object> roots) throws ReflectiveOperationException, IOException {
        List<Object> zips = new ArrayList<>();
        Set<Object> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Object> open = new ArrayDeque<>(roots);
        while (!open.isEmpty()) {
            Object next = open.poll();
            if (next == null || !seen.add(next)) {
                continue;
            }
            if (next.getClass().getName().equals(ZIP)) {
                zips.add(next);
            } else if (next instanceof Map<?, ?> map) {
                synchronized (next) {
                    open.addAll(map.values().stream().filter(java.util.Objects::nonNull).toList());
                }
            } else if (next instanceof Collection<?> list) {
                open.addAll(list.stream().filter(java.util.Objects::nonNull).toList());
            } else if (next instanceof Path path) {
                open.add(path.getFileSystem());
            } else if (leadsOn(next.getClass())) {
                follow(next, open);
            }
        }
        for (Object zip : zips) {
            move(zip);
        }
        // What an earlier start of the game left, with other versions of the mods.
        if (Files.isDirectory(folder)) {
            try (DirectoryStream<Path> old = Files.newDirectoryStream(folder, "*-*.jar")) {
                for (Path each : old) {
                    if (!files.containsKey(each.getFileName().toString())) {
                        Files.deleteIfExists(each);
                    }
                }
            }
        }
    }

    private static boolean leadsOn(Class<?> type) {
        String name = type.getName();
        return !type.isHidden() && (name.startsWith("cpw.mods.niofs.") || name.startsWith("net.minecraftforge.jarjar.nio."));
    }

    private void follow(Object from, Deque<Object> open) throws ReflectiveOperationException {
        if (from instanceof Record record) {
            // Unsafe does not look into records.
            for (var part : record.getClass().getRecordComponents()) {
                if (FileSystem.class.isAssignableFrom(part.getType())) {
                    try {
                        open.add(lookup.unreflect(part.getAccessor()).invoke(record));
                    } catch (Throwable e) {
                        throw new ReflectiveOperationException(e);
                    }
                }
            }
            return;
        }
        for (Class<?> type = from.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!field.getType().isPrimitive() && !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    Object value = unsafe.getObject(from, unsafe.objectFieldOffset(field));
                    if (value != null && (value instanceof FileSystem || value instanceof Map || value instanceof Collection || value instanceof Path || leadsOn(value.getClass()))) {
                        open.add(value);
                    }
                }
            }
            if (type.getSuperclass() == null || !leadsOn(type.getSuperclass())) {
                break;
            }
        }
    }

    private void move(Object zip) throws ReflectiveOperationException, IOException {
        long at = unsafe.objectFieldOffset(zip.getClass().getDeclaredField("ch"));
        Object channel = unsafe.getObject(zip, at);
        if (channel == null || !channel.getClass().getName().equals(IN_MEMORY) || !((SeekableByteChannel) channel).isOpen() || writes(zip)) {
            return;
        }
        byte[] content = (byte[]) unsafe.getObject(channel, unsafe.objectFieldOffset(channel.getClass().getDeclaredField("buf")));
        int size = (int) ((SeekableByteChannel) channel).size();
        if (content == null || size < LEAST_BYTES || size > content.length) {
            return;
        }
        unsafe.putObjectVolatile(zip, at, file(content, size));
        emptied.add(channel);
        bytes += content.length;
    }

    /** Whether somebody has changed the jar; then its changes are left alone. */
    private boolean writes(Object zip) throws ReflectiveOperationException {
        return unsafe.getBoolean(zip, unsafe.objectFieldOffset(zip.getClass().getDeclaredField("hasUpdate")));
    }

    private FromFile file(byte[] content, int size) throws IOException {
        CRC32 sum = new CRC32();
        sum.update(content, 0, size);
        String name = Long.toHexString(sum.getValue()) + "-" + size + ".jar";
        FromFile known = files.get(name);
        if (known != null) {
            return known;
        }
        Files.createDirectories(folder);
        Path file = folder.resolve(name);
        if (!same(file, content, size)) {
            Path part = folder.resolve(name + ".part");
            try (var out = Files.newOutputStream(part)) {
                out.write(content, 0, size);
            }
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        }
        FromFile made = new FromFile(new RandomAccessFile(file.toFile(), "r"), size);
        files.put(name, made);
        return made;
    }

    private static boolean same(Path file, byte[] content, int size) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) != size) {
            return false;
        }
        byte[] there = Files.readAllBytes(file);
        return java.util.Arrays.equals(there, 0, there.length, content, 0, size);
    }

    /** Frees the memory; the channels themselves stay, because Forge asks them whether they are open. */
    private void forget() throws ReflectiveOperationException {
        for (Object channel : emptied) {
            unsafe.putObjectVolatile(channel, unsafe.objectFieldOffset(channel.getClass().getDeclaredField("buf")), new byte[0]);
        }
        emptied.clear();
    }

    /**
     * Reads from a file. Unlike Java's own channel it does not close when the thread that reads is interrupted, which would
     * make the jar unreadable for everybody. {@link #position(long)} gives a reader of its own, so that two threads cannot
     * disturb each other.
     */
    static final class FromFile implements SeekableByteChannel {
        private final RandomAccessFile file;
        private final long size;
        private long position;

        FromFile(RandomAccessFile file, long size) {
            this.file = file;
            this.size = size;
        }

        @Override
        public int read(ByteBuffer to) throws IOException {
            if (position >= size) {
                return -1;
            }
            int count = (int) Math.min(to.remaining(), size - position);
            byte[] part = to.hasArray() ? to.array() : new byte[count];
            int offset = to.hasArray() ? to.arrayOffset() + to.position() : 0;
            synchronized (file) {
                file.seek(position);
                file.readFully(part, offset, count);
            }
            if (to.hasArray()) {
                to.position(to.position() + count);
            } else {
                to.put(part, 0, count);
            }
            position += count;
            return count;
        }

        @Override
        public SeekableByteChannel position(long to) {
            FromFile reader = new FromFile(file, size);
            reader.position = to;
            return reader;
        }

        @Override
        public long position() {
            return position;
        }

        @Override
        public long size() {
            return size;
        }

        @Override
        public boolean isOpen() {
            return true;
        }

        /** Shared by all file systems of the same jar: stays open until the game ends. */
        @Override
        public void close() {
        }

        @Override
        public int write(ByteBuffer from) {
            throw new NonWritableChannelException();
        }

        @Override
        public SeekableByteChannel truncate(long to) {
            throw new NonWritableChannelException();
        }
    }
}
