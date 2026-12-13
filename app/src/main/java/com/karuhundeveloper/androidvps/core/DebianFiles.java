package com.karuhundeveloper.androidvps.core;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashSet;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Read-only browser for app-private Debian data. All child paths use anchored directory handles. */
public final class DebianFiles {
    private static final int MAX_ENTRIES = 4000;
    private static final int MAX_DEPTH = 64;
    private static final int TEXT_LIMIT = 64 * 1024;
    private static final Set<OpenOption> READ_ONLY = Collections.unmodifiableSet(
        new HashSet<OpenOption>(Arrays.asList(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)));

    public enum Kind { DIRECTORY, FILE, LINK, OTHER }
    public enum Problem { NOT_TEXT, TOO_LARGE, UNSUPPORTED }

    public static final class FileProblem extends IOException {
        public final Problem problem;
        FileProblem(Problem problem) {
            super(problem.name());
            this.problem = problem;
        }
    }

    public static final class Entry {
        public final String name;
        public final Kind kind;
        public final long size;
        public final long modifiedMillis;
        Entry(String name, Kind kind, long size, long modifiedMillis) {
            this.name = name;
            this.kind = kind;
            this.size = size;
            this.modifiedMillis = modifiedMillis;
        }
    }

    public static final class Listing {
        public final List<Entry> entries;
        public final boolean limited;
        Listing(List<Entry> entries, boolean limited) {
            this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
            this.limited = limited;
        }
    }

    private interface Read<T> {
        T run(SecureDirectoryStream<Path> directory) throws IOException;
    }

    private final Path root;

    public DebianFiles(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    private Path segment(String name) throws IOException {
        if (name.isEmpty() || name.equals(".") || name.equals("..") || name.indexOf('/') >= 0 || name.indexOf(0) >= 0) {
            throw new IOException("Invalid Debian path component");
        }
        return root.getFileSystem().getPath(name);
    }

    private <T> T readAt(List<String> components, Read<T> operation) throws IOException {
        if (components.size() > MAX_DEPTH) throw new IOException("Directory nesting limit reached");
        try (DirectoryStream<Path> host = Files.newDirectoryStream(root.getParent())) {
            if (!(host instanceof SecureDirectoryStream)) {
                // Do not fall back to path-based opens: links can change between checks and opens.
                throw new FileProblem(Problem.UNSUPPORTED);
            }
            @SuppressWarnings("unchecked")
            SecureDirectoryStream<Path> parent = (SecureDirectoryStream<Path>) host;
            SecureDirectoryStream<Path> current = parent.newDirectoryStream(root.getFileName(), LinkOption.NOFOLLOW_LINKS);
            try {
                for (String part : components) {
                    SecureDirectoryStream<Path> next = current.newDirectoryStream(segment(part), LinkOption.NOFOLLOW_LINKS);
                    try {
                        current.close();
                    } finally {
                        current = next;
                    }
                }
                return operation.run(current);
            } finally {
                current.close();
            }
        }
    }

    private BasicFileAttributes attributes(SecureDirectoryStream<Path> dir, Path name) throws IOException {
        return dir.getFileAttributeView(name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS).readAttributes();
    }

    public Listing list(List<String> components) throws IOException {
        return readAt(components, dir -> {
            List<Entry> entries = new ArrayList<>();
            int scanned = 0;
            boolean limited = false;
            for (Path entry : dir) {
                if (scanned++ == MAX_ENTRIES) {
                    limited = true;
                    break;
                }
                Path name = entry.getFileName();
                BasicFileAttributes attr;
                try {
                    attr = attributes(dir, name);
                } catch (IOException ignored) {
                    continue; // An entry can disappear while the user is looking at this folder.
                }
                Kind kind = attr.isSymbolicLink() ? Kind.LINK : attr.isDirectory() ? Kind.DIRECTORY
                    : attr.isRegularFile() ? Kind.FILE : Kind.OTHER;
                entries.add(new Entry(name.toString(), kind, attr.size(), attr.lastModifiedTime().toMillis()));
            }
            entries.sort(Comparator.<Entry>comparingInt(e -> e.kind == Kind.DIRECTORY ? 0 : 1)
                .thenComparing(e -> e.name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(e -> e.name));
            return new Listing(entries, limited);
        });
    }

    public String readText(List<String> components, String file) throws IOException {
        final Path name = segment(file);
        return readAt(components, dir -> {
            final BasicFileAttributes attr = attributes(dir, name);
            if (!attr.isRegularFile()) throw new FileProblem(Problem.NOT_TEXT);
            if (attr.size() > TEXT_LIMIT) throw new FileProblem(Problem.TOO_LARGE);
            ByteBuffer data = ByteBuffer.allocate(TEXT_LIMIT + 1);
            try (SeekableByteChannel channel = dir.newByteChannel(name, READ_ONLY)) {
                while (data.hasRemaining() && channel.read(data) > 0) {
                    // Keep the read bounded even if a regular file grows after checking its metadata.
                }
            }
            if (data.position() > TEXT_LIMIT) throw new FileProblem(Problem.TOO_LARGE);
            data.flip();
            try {
                String text = StandardCharsets.UTF_8.newDecoder().decode(data).toString();
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    if (Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t') {
                        throw new FileProblem(Problem.NOT_TEXT);
                    }
                }
                return text;
            } catch (CharacterCodingException e) {
                throw new FileProblem(Problem.NOT_TEXT);
            }
        });
    }
}
