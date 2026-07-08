import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Random;
import java.util.Scanner;

public class TestExample {
    public static void main(String[] args) {
        QuicksearchIndex<String> index;
        index = QuicksearchIndex.<String>builder()
            .filter(s -> s.toLowerCase().trim())
            .build();

        System.out.println("[Indexing]");
        int count = 10000000;
        for (int i = 0; i < count; ++i) {
            String str = randomString();
            index.add(str);
            if (i % 10000 == 0) {
                System.out.println(i + " / " + count);
            }
        }
        System.out.println("[End Indexing]");

        index.add("idmap0192abcdef29391");

        System.out.println(index.find("abcd"));

        Scanner scanner = new Scanner(System.in);
        while (true) {
            String str = scanner.nextLine();

            System.out.println(index.find(str));
        }
    }

    static Random random = new Random();
    static String characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_*/-+{}()[]";
    public static String randomString() {
        int length = random.nextInt(10, 20);
        StringBuilder result = new StringBuilder(length);

        for (int i = 0; i < 8; i++) {
            result.append(characters.charAt(random.nextInt(characters.length())));
        }

        return result.toString();
    }
}
