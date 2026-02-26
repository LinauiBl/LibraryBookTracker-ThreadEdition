import java.io.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class LibraryBookTracker {

    // Shared variables between threads
    private static List<Book> books = new ArrayList<>();
    private static String logPath;
    private static int validBooks = 0;
    private static int errors = 0;
    private static int searchResults = 0;
    private static int booksAdded = 0;

    // Thread 1: FileReader
    static class FileReaderThread implements Runnable {
        private String filePath;

        public FileReaderThread(String filePath) {
            this.filePath = filePath;
        }

        @Override
        public void run() {
            System.out.println("[Thread 1 - FileReader] Started");
            try {
                try {
                    FileWriter fw = new FileWriter(filePath, true);
                    fw.close();
                } catch (IOException e) {
                    System.out.println("Could not create file: " + filePath);
                }

                BufferedReader reader = new BufferedReader(new FileReader(filePath));
                String line;

                while ((line = reader.readLine()) != null) {
                    try {
                        Book book = parseLine(line);
                        books.add(book);
                        validBooks++;
                    } catch (BookCatalogException e) {
                        logError(line, e, logPath);
                        errors++;
                    }
                }
                reader.close();

            } catch (IOException e) {
                System.out.println("Error reading file: " + e.getMessage());
            }
            System.out.println("[Thread 1 - FileReader] Finished");
        }
    }

    // Thread 2: OperationAnalyzer

    static class OperationAnalyzerThread implements Runnable {
        private String operation;
        private String filePath;

        public OperationAnalyzerThread(String operation, String filePath) {
            this.operation = operation;
            this.filePath = filePath;
        }

        @Override
        public void run() {
            System.out.println("[Thread 2 - OperationAnalyzer] Started");
            try {
                if (operation.length() == 13 && isAllDigits(operation)) {
                    searchByISBN(books, operation);
                    searchResults = 1;

                } else if (operation.contains(":")) {
                    addBook(books, operation, filePath);
                    booksAdded = 1;

                } else {
                    searchByTitle(books, operation);
                    searchResults = 1;
                }

            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
            System.out.println("[Thread 2 - OperationAnalyzer] Finished");
        }
    }

    public static void main(String[] args) {
        try {
            if (args.length < 2) {
                throw new InsufficientArgumentsException("Need 2 arguments: catalog file and operation");
            }

            if (!args[0].endsWith(".txt")) {
                throw new InvalidFileNameException("File must end with .txt");
            }

            logPath = args[0].replace(".txt", "_errors.log");

            // Thread 1
            Thread fileThread = new Thread(new FileReaderThread(args[0]));
            fileThread.start();
            fileThread.join(); // WAIT - Thread 1 finishes completely

            // Thread 2
            Thread opThread = new Thread(new OperationAnalyzerThread(args[1], args[0]));
            opThread.start();
            opThread.join(); // WAIT - Thread 2 finishes

            System.out.println("Valid records: " + validBooks);
            System.out.println("Search results: " + searchResults);
            System.out.println("Books added: " + booksAdded);
            System.out.println("Errors: " + errors);

        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());

        } finally {
            System.out.println("Thank you for using the Library Book Tracker.");
        }
    }

   
    private static Book parseLine(String line) throws BookCatalogException {
        String[] parts = line.split(":");

        if (parts.length < 4) {
            throw new MalformedBookEntryException("Missing fields in line");
        }

        String title  = parts[0].trim();
        String author = parts[1].trim();
        String isbn   = parts[2].trim();
        String copies = parts[3].trim();

        if (title.isEmpty()) {
            throw new MalformedBookEntryException("Title is empty");
        }
        if (author.isEmpty()) {
            throw new MalformedBookEntryException("Author is empty");
        }
        if (isbn.length() != 13) {
            throw new InvalidISBNException("ISBN must be exactly 13 digits");
        }
        if (!isAllDigits(isbn)) {
            throw new InvalidISBNException("ISBN must contain digits only");
        }

        int numCopies;
        try {
            numCopies = Integer.parseInt(copies);
        } catch (Exception e) {
            throw new MalformedBookEntryException("Copies must be a number");
        }
        if (numCopies <= 0) {
            throw new MalformedBookEntryException("Copies must be greater than 0");
        }

        return new Book(title, author, isbn, numCopies);
    }

    private static boolean isAllDigits(String str) {
        for (int i = 0; i < str.length(); i++) {
            if (!Character.isDigit(str.charAt(i))) return false;
        }
        return true;
    }

    private static void searchByTitle(List<Book> books, String keyword) {
        List<Book> results = new ArrayList<>();

        for (Book book : books) {
            if (book.getTitle().toLowerCase().contains(keyword.toLowerCase())) {
                results.add(book);
            }
        }

        if (results.isEmpty()) {
            System.out.println("No books found with title containing: " + keyword);
        } else {
            printBooks(results);
        }
    }

    private static void searchByISBN(List<Book> books, String isbn) throws BookCatalogException {
        List<Book> results = new ArrayList<>();

        for (Book book : books) {
            if (book.getIsbn().equals(isbn)) results.add(book);
        }

        if (results.size() > 1) {
            throw new DuplicateISBNException("More than one book found with ISBN: " + isbn);
        } else if (results.isEmpty()) {
            System.out.println("No book found with ISBN: " + isbn);
        } else {
            printBooks(results);
        }
    }

    private static void addBook(List<Book> books, String record, String filePath)
            throws BookCatalogException, IOException {
        Book newBook = parseLine(record);
        books.add(newBook);

        Collections.sort(books, (book1, book2) ->
                book1.getTitle().compareTo(book2.getTitle()));

        saveToFile(books, filePath);

        List<Book> added = new ArrayList<>();
        added.add(newBook);
        printBooks(added);
    }

    private static void saveToFile(List<Book> books, String filePath) throws IOException {
        PrintWriter writer = new PrintWriter(new FileWriter(filePath));

        for (Book book : books) {
            writer.println(book.getTitle() + ":" +
                          book.getAuthor() + ":" +
                          book.getIsbn() + ":" +
                          book.getCopies());
        }
        writer.close();
    }

    private static void printBooks(List<Book> results) {
        System.out.printf("%-30s %-25s %-15s %5s%n", "Title", "Author", "ISBN", "Copies");
        System.out.println("-".repeat(78));

        for (Book book : results) {
            System.out.printf("%-30s %-25s %-15s %5s%n",
                    book.getTitle(),
                    book.getAuthor(),
                    book.getIsbn(),
                    String.valueOf(book.getCopies()));
        }
    }

    private static void logError(String offendingText, Exception e, String logPath) {
        try {
            PrintWriter writer = new PrintWriter(new FileWriter(logPath, true));
            writer.println("[" + LocalDateTime.now() + "] " +
                          "INVALID LINE: " + offendingText +
                          " -> " + e.getClass().getSimpleName() + ": " + e.getMessage());
            writer.close();
        } catch (IOException ex) {
            System.out.println("Could not write to log file");
        }
    }
}