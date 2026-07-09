package quicksearch;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

public class QuicksearchIndex<V> {
    /**
     * The inverted index contains all of the n-grams that points to a set of documents such that the key of the documents contains the n-grams
    **/
    private final Long2ObjectOpenHashMap<IntOpenHashSet> invertedIndex;

    /**
     * The list contains an ordered version of all documents
     **/
    private final ArrayList<V> list;

    /**
     * GetKey is a lambda expression/functional interface that associates to each document its key (of type String).
     **/
    private final GetKey<V> getKey;

    /**
     * The filter acts as a normalizer to string search fields applied both at indexing and query time.
     **/
    private final Filter filter;

    /**
     * The size of the n-grams is the string length of the n-grams stored in the index.
     * By default, nGramSize = 3 but this can be finetuned by the user depending on the profile of their data.
     **/
    private final int nGramSize = 3;

    /**
     * GetKey<V> is the lambda expression/functional interface that associates to each document of type V its searchable String key
     * Example : document -> document.id
     */
    @FunctionalInterface
    public interface GetKey<V> {
        String get(V document);
    }

    public static class Keys {
        /**
         * Keys::keys concatenates String key operations to make it easier to index on multiple keys for a same document
         */
        @SafeVarargs
        public static<U> GetKey<U> keys(GetKey<U>... keys) {
            return (doc -> {
                StringBuilder sb = new StringBuilder();

                for (GetKey<U> keyMap : keys) {
                    String key = keyMap.get(doc);

                    if (key != null) {
                        sb.append(key);
                        sb.append(" ");
                    }
                }

                return sb.toString();
            });
        }
    }

    /**
     * Filter is the lambda expression/functional interface that normalizes the text at index time and query time
     * Example : s -> s.toLowercase().trim()
     *           s -> Normalizer.normalize(s, Normalizer.Form.NFD)
     */
    @FunctionalInterface
    public interface Filter {
        String filter(String s);
    }

    /**
     * Creates a QuicksearchIndex with no filter and associates as a key to each document its string representation using toString()
     */
    private QuicksearchIndex() {
        this(Object::toString);
    }

    /**
     * Creates a QuicksearchIndex and no filter
     * @param getKey associates to each document of type V its searchable String key
     */
    private QuicksearchIndex(GetKey<V> getKey) {
        this(getKey,  s -> s);
    }

    /**
     *
     * @param getKey associates to each document of type V its searchable String key
     * @param filter is the lambda expression/functional interface that normalizes the text at index time and query time
     *  Example : s -> s.toLowercase().trim()
     *            s -> Normalizer.normalize(s, Normalizer.Form.NFD)
     */
    private QuicksearchIndex(GetKey<V> getKey, Filter filter) {
        if (getKey == null) {
            throw new NoSuchElementException("getKey cannot be null");
        }

        if (filter == null) {
            throw new NoSuchElementException("filter cannot be null");
        }

        this.invertedIndex = new Long2ObjectOpenHashMap<>();
        this.getKey = getKey;
        this.list = new ArrayList<>();
        this.filter = filter;
    }

    public static <V> Builder<V> builder() {
        return new Builder<>();
    }

    public static class Builder<V> {
        private GetKey<V> getKey = Object::toString;
        private Filter filter = s -> s;
        private int nGramSize = 3;

        /**
         * Sets the key mapping between document to search key.
         * @param getKey associates to each document of type V its searchable String key. By default, getKey is Object::toString()
         * @return the builder.
         */
        public Builder<V> keyMapping(GetKey<V> getKey) {
            this.getKey = getKey;
            return this;
        }

        /**
         * Sets the filter that normalizes the text at index and query time.
         * @param filter is the lambda expression/functional interface that normalizes the text at index time and query time. By default, filter is identity.
         * @return the builder.
         */
        public Builder<V> filter(Filter filter) {
            this.filter = filter;
            return this;
        }

        /**
         * Builds the index object.
         * @return a QuicksearchIndex<V> with options provided in the builder.
         */
        public QuicksearchIndex<V> build() {
            return new QuicksearchIndex<>(
                getKey,
                filter
            );
        }
    }

    /**
     * @return an unmodifiable version of the List of documents
     */
    public List<V> asList() {
        return Collections.unmodifiableList(list);
    }

    /**
     * Adds a document to the index.
     * @param document the document to add to the search index. String key of the document is normalized using the filter.
     * @return true if the underlying list collection changed.
     */
    public boolean add(V document) {
        if (!this.list.add(document)) {
            return false;
        }

        int docId = this.list.size() - 1;

        for (Long gram : getNGrams(this.filter.filter(this.getKey.get(document)))) {
            this.invertedIndex
                .computeIfAbsent(gram, k -> new IntOpenHashSet())
                .add(docId);
        }

        return true;
    }

    /**
     * Removes a document from the index
     * @param document the document to remove from the index
     * @return true if this list contained the specified element
     */
    public boolean remove(V document) {
        int docId = this.list.indexOf(document);

        if (!this.list.remove(document)) {
            return false;
        }

        for (Long gram : getNGrams(this.filter.filter(this.getKey.get(document)))) {
            this.invertedIndex.get(gram).remove(docId);
        }

        return true;
    }

    /**
     * Removes all documents
     */
    public void clear() {
        this.list.clear();
        this.invertedIndex.clear();
    }

    /**
     * Checks if the index is empty
     */
    public boolean isEmpty() {
        return this.list.isEmpty();
    }

    /**
     * @return a sequential Stream over the elements of the index
     */
    public Stream<V> stream() {
        return this.list.stream();
    }

    /**
     * Makes an efficient search using the inverted index if the substring has a length greater or equal than nGramSize.
     * It has two phases: generates a set of candidates with matching the n-grams in the inverted index, then proceeds to verify each candidate.
     * Otherwise, if the length of normalized substring is less than nGramSize, fallback to linear search.
     *
     * @param substring the substring to search in the index. Normalized by the filter.
     * @return a set of all the documents that contains the substring
     */
    public Set<V> find(String substring) {
        String filteredSubstring = this.filter.filter(substring);

        // Fallback
        if (filteredSubstring.length() < nGramSize) {

            return list.stream()
                .filter(document -> this.filter.filter(getKey.get(document)).contains(filteredSubstring))
                .collect(Collectors.toSet());
        }

        // Analysis
        Stream<V> candidates = findCandidates(filteredSubstring);

        // Synthesis
        return candidates
            .filter(candidate -> this.filter.filter(getKey.get(candidate)).contains(filteredSubstring))
            .collect(Collectors.toSet());
    }


    /**
     * Makes an efficient search as a Stream<V> >using the inverted index if the substring has a length greater or equal than nGramSize.
     * It has two phases: generates a set of candidates with matching the n-grams in the inverted index, then proceeds to verify each candidate.
     * Otherwise, if the length of normalized substring is less than nGramSize, fallback to linear search.
     *
     * @param substring the substring to search in the index. Normalized by the filter.
     * @returna a sequential Stream<V> of all the documents that contains the substring
     */
    public Stream<V> findStream(String substring) {
        String filteredSubstring = this.filter.filter(substring);

        if (filteredSubstring.length() < nGramSize) {
            return list.stream()
                .filter(document -> this.filter.filter(getKey.get(document)).contains(filteredSubstring));
        }

        return findCandidates(filteredSubstring)
            .filter(document -> this.filter.filter(getKey.get(document)).contains(filteredSubstring));
    }

    /**
     * Analyzes the text after normalization. Gives the set of all n-grams for the given text.
     * @param text is the String to analyze
     * @return the set of n-grams for the given text after normalization
     */
    public Stream<String> analyze(String text) {
        LongOpenHashSet ngrams = getNGrams(this.filter.filter(text));
        return ngrams.stream().map(this::extractNGram);
    }

    private Stream<V> findCandidates(String substring) {
        LongOpenHashSet nGrams = getNGrams(substring);

        if (nGrams.isEmpty()) {
            return Stream.of();
        }

        // for every nGram only keep documents containing nGram
        LongIterator iterator = nGrams.iterator();
        IntOpenHashSet first = this.invertedIndex.get(iterator.next());

        if (first == null) {
            return Stream.of();
        }

        IntOpenHashSet candidates = new IntOpenHashSet(first);

        while (iterator.hasNext()) {
            IntOpenHashSet documents = this.invertedIndex.get(iterator.next());

            if (documents == null) {
                return Stream.of();
            }

            candidates.retainAll(documents);
        }

        // convert to documents afterwards
        return candidates.stream().map(docId -> this.list.get(docId));
    }

    private LongOpenHashSet getNGrams(String text) {
        LongOpenHashSet nGrams = new LongOpenHashSet();

        for (int i = 0; i <= text.length() - nGramSize; i++) {
            long gram = getNGramCode(text, i);

            nGrams.add(gram);
        }

        return nGrams;
    }

    private long getNGramCode(String text, int i) {
        int length = text.length();

        return getNGramCode(
            text.charAt(i),
            text.charAt(i + 1),
            text.charAt(i + 2)
        );
    }

    private String extractNGram(long nGramCode) {
        char c0 = (char) ((nGramCode >> 32) & 0xFFFF);
        char c1 = (char) ((nGramCode >> 16) & 0xFFFF);
        char c2 = (char) (nGramCode & 0xFFFF);

        return new String(new char[]{c0, c1, c2});
    }

    private long getNGramCode(char c0, char c1, char c2) {
        return ((long) c0 << 32) | ((long) c1 << 16) | c2;
    }
}
