package quicksearch.example;

import quicksearch.QuicksearchIndex;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.util.Scanner;
import java.util.Set;

public class DictionaryExample {
    public static void main(String[] args) throws IOException {
        QuicksearchIndex<String> index;
        index = QuicksearchIndex.<String>builder()
                .filter(s -> Normalizer.normalize(s.toLowerCase().trim(), Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", ""))
                .build();

        System.out.println("[Indexing]");

        for (String word : Files.readAllLines(Paths.get("data/words.txt"))) {
            index.add(word);
        }
        System.out.println("[End Indexing]");

        Scanner scanner = new Scanner(System.in);
        while (true) {
            String str = scanner.nextLine();

            for (String word : index.find(str)) {
                System.out.println("- " + word + " ".repeat(25 - word.length()) + " [" + word.length() + " LETTERS]");
            }
        }
    }
}
