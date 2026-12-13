package com.karuhundeveloper.androidvps.core;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Extract a user-supplied ZIP as inert files inside a new app-private staging directory. */
public final class ProjectZipImporter {
    public static final long MAX_ARCHIVE_BYTES = 128L * 1024 * 1024;
    public static final long MAX_TOTAL_BYTES = 512L * 1024 * 1024;
    public static final long MAX_FILE_BYTES = 64L * 1024 * 1024;
    public static final int MAX_ENTRIES = 10_000;
    private static final int MAX_TREE_PATHS = 20_000;
    private static final int MAX_NAME_BYTES = 1024;
    private static final int MAX_DEPTH = 32;
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final long MAX_CENTRAL_BYTES = 24L * 1024 * 1024;

    private ProjectZipImporter() {}

    /**
     * Returns the count of extracted regular files. The caller owns the input stream and must
     * discard the entire staging directory on failure; do not publish it before success.
     * stagingRoot must already exist, be empty, and be controlled only by the importing app.
     */
    public static int unpack(InputStream archive, Path stagingRoot) throws IOException {
        if (!Files.isDirectory(stagingRoot, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("ZIP staging location is not a private directory.");
        }
        Path root = stagingRoot.toRealPath();
        try (DirectoryStream<Path> children = Files.newDirectoryStream(root)) {
            if (children.iterator().hasNext()) throw new IOException("ZIP staging directory is not empty.");
        }
        Path spool = Files.createTempFile(root, ".androidvps-zip-", ".tmp");
        try {
            try (OutputStream compressed = new BufferedOutputStream(Files.newOutputStream(spool))) {
                copy(archive, compressed, MAX_ARCHIVE_BYTES, null);
            }
            List<CentralEntry> central = inspectCentralDirectory(spool);
            try (ZipFile zip = new ZipFile(spool.toFile())) {
                return extract(zip, central, root, spool);
            }
        } finally {
            Files.deleteIfExists(spool);
        }
    }

    private static int extract(ZipFile zip, List<CentralEntry> central, Path root, Path spool)
            throws IOException {
        List<PlannedFile> files = new ArrayList<>();
        // True = directory, false = regular file. Parents created implicitly count against the cap.
        Map<Path, Boolean> tree = new HashMap<>();
        Map<Path, Boolean> explicit = new HashMap<>();
        List<Path> parentsFirst = new ArrayList<>();
        long total = 0;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        for (CentralEntry metadata : central) {
            if (!entries.hasMoreElements()) throw malformed();
            ZipEntry entry = entries.nextElement();
            if (entry.getSize() != metadata.size || entry.getCompressedSize() != metadata.compressed
                    || entry.getCrc() != metadata.crc || entry.getMethod() != metadata.method) {
                throw malformed();
            }
            boolean directory = entry.isDirectory();
            int type = metadata.unixType;
            if ((type != 0 && type != 0x4000 && type != 0x8000)
                    || ((type == 0x4000 || metadata.dosDirectory) && !directory)
                    || (type == 0x8000 && directory)) {
                throw new IOException("ZIP links and special files are not allowed.");
            }
            Path output = resolveSafe(root, entry.getName(), directory);
            if (output.equals(spool) || explicit.put(output, directory) != null) {
                throw new IOException("ZIP contains a duplicate path.");
            }
            List<Path> missing = new ArrayList<>();
            for (Path parent = output.getParent(); !root.equals(parent); parent = parent.getParent()) {
                Boolean existing = tree.get(parent);
                if (Boolean.FALSE.equals(existing)) throw new IOException("ZIP path conflicts with a file.");
                if (Boolean.TRUE.equals(existing)) break;
                missing.add(parent);
            }
            for (int i = missing.size() - 1; i >= 0; i--) {
                addPath(tree, parentsFirst, missing.get(i));
            }
            Boolean previous = tree.get(output);
            if (directory) {
                if (Boolean.FALSE.equals(previous) || metadata.size != 0 || metadata.crc != 0) {
                    throw malformed();
                }
                if (previous == null) addPath(tree, parentsFirst, output);
            } else {
                if (previous != null) throw new IOException("ZIP path conflicts with a directory.");
                if (metadata.size > MAX_FILE_BYTES || total + metadata.size > MAX_TOTAL_BYTES) {
                    throw new IOException("ZIP expanded size exceeds the import limit.");
                }
                total += metadata.size;
                tree.put(output, false);
                checkTreeSize(tree);
                files.add(new PlannedFile(entry, output));
            }
        }
        if (entries.hasMoreElements() || files.isEmpty()) throw malformed();

        for (Path parent : parentsFirst) Files.createDirectory(parent);
        for (PlannedFile file : files) {
            CRC32 crc = new CRC32();
            try (InputStream input = zip.getInputStream(file.entry);
                 OutputStream output = new BufferedOutputStream(Files.newOutputStream(file.path,
                         StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS))) {
                long written = copy(input, output, file.entry.getSize(), crc);
                if (written != file.entry.getSize() || crc.getValue() != file.entry.getCrc()) {
                    throw new IOException("ZIP file failed its integrity check.");
                }
            }
        }
        return files.size();
    }

    private static Path resolveSafe(Path root, String name, boolean directory) throws IOException {
        if (directory) name = name.substring(0, name.length() - 1);
        if (name.isEmpty() || name.length() > MAX_NAME_BYTES || name.indexOf('\\') >= 0
                || name.indexOf(':') >= 0) {
            throw new IOException("ZIP contains an unsafe path.");
        }
        String[] segments = name.split("/", -1);
        if (segments.length > MAX_DEPTH) throw new IOException("ZIP path is too deep.");
        Path current = root;
        for (String segment : segments) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw new IOException("ZIP contains an unsafe path.");
            }
            for (int i = 0; i < segment.length(); i++) {
                if (Character.isISOControl(segment.charAt(i))) throw new IOException("ZIP contains an unsafe path.");
            }
            // The archive is never allowed to create or follow a symbolic link.
            current = current.resolve(segment);
        }
        return current;
    }

    private static void addPath(Map<Path, Boolean> tree, List<Path> directories, Path path)
            throws IOException {
        tree.put(path, true);
        checkTreeSize(tree);
        directories.add(path);
    }

    private static void checkTreeSize(Map<Path, Boolean> tree) throws IOException {
        if (tree.size() > MAX_TREE_PATHS) throw new IOException("ZIP contains too many paths.");
    }

    private static long copy(InputStream input, OutputStream output, long maximum, CRC32 crc)
            throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        long count = 0;
        for (int n; (n = input.read(buffer)) != -1; ) {
            if (Thread.currentThread().isInterrupted()) throw new IOException("ZIP import interrupted.");
            if (n == 0) continue;
            count += n;
            if (count > maximum) throw new IOException("ZIP size exceeds the import limit or its metadata.");
            if (crc != null) crc.update(buffer, 0, n);
            output.write(buffer, 0, n);
        }
        return count;
    }

    /** ZipEntry has no Unix mode accessor on Android; validate it in the central directory. */
    private static List<CentralEntry> inspectCentralDirectory(Path path) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(path.toFile(), "r")) {
            long end = findEnd(in);
            in.seek(end + 4);
            int disk = u16(in);
            int centralDisk = u16(in);
            int onDisk = u16(in);
            int count = u16(in);
            long length = u32(in);
            long start = u32(in);
            if (disk != 0 || centralDisk != 0 || onDisk != count || count == 0
                    || count > MAX_ENTRIES || length > MAX_CENTRAL_BYTES || start + length != end) {
                throw malformed();
            }
            List<CentralEntry> result = new ArrayList<>(count);
            TreeMap<Long, Long> occupied = new TreeMap<>();
            in.seek(start);
            for (int i = 0; i < count; i++) {
                long header = in.getFilePointer();
                if (header + 46L > end || u32(in) != 0x02014b50L) throw malformed();
                u16(in); // version made by
                u16(in); // version needed
                int flags = u16(in);
                int method = u16(in);
                u32(in); // timestamp
                long crc = u32(in);
                long compressed = u32(in);
                long size = u32(in);
                int nameLength = u16(in);
                int extraLength = u16(in);
                int commentLength = u16(in);
                int startingDisk = u16(in);
                u16(in); // internal attributes
                long external = u32(in);
                long local = u32(in);
                long next = header + 46L + nameLength + extraLength + commentLength;
                if (startingDisk != 0 || (flags & 0x2041) != 0 || (method != 0 && method != 8)
                        || nameLength == 0 || nameLength > MAX_NAME_BYTES || next > end
                        || local + 30L > start || size == 0xffffffffL || compressed == 0xffffffffL) {
                    throw malformed();
                }
                byte[] name = new byte[nameLength];
                in.readFully(name);
                in.seek(local);
                if (u32(in) != 0x04034b50L) throw malformed();
                u16(in); // version needed
                if (u16(in) != flags || u16(in) != method) throw malformed();
                in.seek(local + 26);
                if (u16(in) != nameLength) throw malformed();
                int localExtra = u16(in);
                long data = local + 30L + nameLength + localExtra;
                long dataEnd = data + compressed;
                if (dataEnd > start) throw malformed();
                byte[] localName = new byte[nameLength];
                in.readFully(localName);
                if (!Arrays.equals(name, localName)) throw malformed();

                Map.Entry<Long, Long> previous = occupied.floorEntry(local);
                Map.Entry<Long, Long> following = occupied.ceilingEntry(local);
                if ((previous != null && previous.getValue() > local)
                        || (following != null && following.getKey() < dataEnd)) {
                    throw malformed();
                }
                occupied.put(local, dataEnd);
                result.add(new CentralEntry(size, compressed, crc, method,
                        (int) ((external >>> 16) & 0xf000L), (external & 0x10L) != 0));
                in.seek(next);
            }
            if (in.getFilePointer() != end) throw malformed();
            return result;
        }
    }

    private static long findEnd(RandomAccessFile in) throws IOException {
        int length = (int) Math.min(in.length(), 65_557L);
        byte[] tail = new byte[length];
        long start = in.length() - length;
        in.seek(start);
        in.readFully(tail);
        for (int i = length - 22; i >= 0; i--) {
            if (tail[i] == 0x50 && tail[i + 1] == 0x4b && tail[i + 2] == 5 && tail[i + 3] == 6) {
                int comment = (tail[i + 20] & 0xff) | ((tail[i + 21] & 0xff) << 8);
                if (i + 22 + comment == length) return start + i;
            }
        }
        throw malformed();
    }

    private static int u16(RandomAccessFile in) throws IOException {
        return in.readUnsignedByte() | (in.readUnsignedByte() << 8);
    }

    private static long u32(RandomAccessFile in) throws IOException {
        return Integer.toUnsignedLong(Integer.reverseBytes(in.readInt()));
    }

    private static IOException malformed() {
        return new IOException("Invalid, empty, or unsupported ZIP. Use an unencrypted standard ZIP.");
    }

    private static final class CentralEntry {
        final long size;
        final long compressed;
        final long crc;
        final int method;
        final int unixType;
        final boolean dosDirectory;

        CentralEntry(long size, long compressed, long crc, int method, int unixType, boolean dosDirectory) {
            this.size = size;
            this.compressed = compressed;
            this.crc = crc;
            this.method = method;
            this.unixType = unixType;
            this.dosDirectory = dosDirectory;
        }
    }

    private static final class PlannedFile {
        final ZipEntry entry;
        final Path path;

        PlannedFile(ZipEntry entry, Path path) {
            this.entry = entry;
            this.path = path;
        }
    }
}
