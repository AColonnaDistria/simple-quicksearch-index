SQSI : Simple QuickSearch Index

A small Java library to perform substring searches for a list of documents.

It works by using a common strategy, storing the data as an inverted index where keys are 3-grams and to each 3-gram is associated a set of documents represented by their IDs.

To be efficient in memory & performance, fastutil data structures were used which avoids boxing and useless allocations, particularly IntOpenHashSet 

3-grams are stored as long

- Supports any object as a `document` given that a lambda expression is given to find its searchable key.
- Supports `filters` to normalize the key at index and search time.

- Build & Run

```bash
mvn clean compile 
```

Several examples can be run :

```bash[README.md](README.md)
mvn exec:java -Dexec.mainClass="quicksearch.example.TestExample"
mvn exec:java -Dexec.mainClass="quicksearch.example.DictionaryExample"
mvn exec:java -Dexec.mainClass="quicksearch.example.FileIndexingExample"
```

- Requirements :

```
it.unimi.dsi:fastutil:8.5.18
```

- Indexation :

When a document is indexed, its string key is extracted and normalized using the filter, and the document ID is added to the set of each 3-gram in the inverted index.

- Search :

A search has three phases :

Normalization: The same normalization filte used during indexing is applied to the query.

Analysis: finding all documents that match all 3-grams of the query. This produces a set of candidate documents that includes both true matches and false positives.

Synthesis/Verification: every candidate is checked by using String::contains and only documents that actually contain the query are returned.

- Usage:

Creating the index :

```Java
QuicksearchIndex<String> index;
index = QuicksearchIndex.<String>builder()
    .filter(doc -> doc.toLowerCase().trim())
    .build();
```

```Java
QuicksearchIndex<User> index;
index = QuicksearchIndex.<User>builder()
    .keyMap(user -> user.getFirstName())
    .filter(Normalizer.normalize(s.toLowerCase().trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", ""))
    .build();
```

For multiple keys (it performs a concatenation of all keys separated by spaces) :

```Java
QuicksearchIndex<User> index;
index = QuicksearchIndex.<User>builder()
    .keyMap(
        QuicksearchIndex.Keys.<User>keys(
            User::getFirstName,
            User::getLastName
        )
    )
    .build();
```

Indexing data :

```Java
User user1 = new User("James", "Abc");

QuicksearchIndex<User> index;

index.add(user1);

index.remove(user1); // removes from the index
```

Classic operations :

```Java
List<User> users = index.asList();        // returns an unmodifiable List of all documents in the index
Stream<User> userStream = index.stream(); // returns a stream of all documents
index.isEmpty();                          // returns if the index is empty
index.clear();                            // removes all documents from the index
```

Performing a search :

```Java
Set<String> docs = index.find("abcd");
Stream<String> docsStream = index.findStream("abcd"); // For using it as a stream
```

Retrieving 3-grams associated to a text :

```Java
Stream<String> grams = index.analyze("abcd");
```
