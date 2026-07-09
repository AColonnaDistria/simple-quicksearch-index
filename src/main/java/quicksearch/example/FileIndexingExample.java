package quicksearch.example;

import quicksearch.QuicksearchIndex;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.Normalizer;
import java.util.*;

public class FileIndexingExample {
    private static boolean checkType(Path file) throws IOException {
        String mimeType = Files.probeContentType(file);

        if (mimeType == null) {
            return false;
        }

        return mimeType.startsWith("text/") ||
            mimeType.equals("application/json") ||
            mimeType.equals("application/xml") ||
            mimeType.equals("application/yaml") ||
            mimeType.equals("application/javascript");
    }
    public static void main(String[] args) throws IOException {
        QuicksearchIndex<FileIndex> index;
        index = QuicksearchIndex.<FileIndex>builder()
            .keyMapping(
                QuicksearchIndex.Keys.<FileIndex>keys(
                    FileIndex::path,
                    FileIndex::content
                )
            )
            .build();

        Scanner scanner = new Scanner(System.in);

        System.out.println("Write path : ");
        String path = scanner.nextLine();

        System.out.println("[Indexing]");

        Files.walkFileTree(
            Paths.get(path),
            EnumSet.noneOf(FileVisitOption.class),
            6, // maximum depth
            new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    if (checkType(file)) {
                        try {
                            index.add(
                                new FileIndex(
                                    file.toAbsolutePath().toString(),
                                    Files.readString(file)
                                )
                            );
                        }
                        catch (Exception e) {}
                    }

                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    System.out.println(dir);
                    return FileVisitResult.CONTINUE;
                }
            }
        );

        System.out.println("[End Indexing]");

        while (true) {
            String str = scanner.nextLine();

            Set<FileIndex> results = index.find(str);
            OptionalInt max_length = results.stream().mapToInt(fileIndex -> fileIndex.path().length()).max();

            if (max_length.isPresent()) {
                int max_length_i32 = max_length.getAsInt();

                index.findStream(str)
                    .sorted(Comparator.comparing(FileIndex::path))
                    .forEach(
                        fileIndex -> {
                            int space_length = max_length_i32 + 10 - fileIndex.path().length();

                            System.out.println(fileIndex.path() + " ".repeat(space_length) + fileIndex.content().substring(0, Math.min(25, fileIndex.content().length())).trim().replace("\n", "") + "...");
                        }
                    );
            }
        }
    }
}
