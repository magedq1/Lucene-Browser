# Kotlin Lucene Browser

A simple, powerful Swing-based application to browse Apache Lucene indexes.

## Features

- **Browse Index**: Navigate through all documents in the index page by page.
- **Search**: Perform complex queries using standard Lucene syntax (supporting `AND`, `OR`, wildcards, etc.).
- **Deep Inspection**: View detailed field information for any document.
- **Index Statistics**: View low-level details about the index (segments, deletions, version).
- **Dynamic Field Detection**: Automatically detects and displays all fields present in the index, even those that are sparse or indexed-only.

## Prerequisites

- **Java JDK 21**: The application is built for Java 21. Gradle can automatically provision a toolchain if needed.
- **Gradle**: A wrapper script (`gradlew`) is included, so a manual Gradle installation is not required.

## How to Run

1. Open a terminal/command prompt in the project root.
2. Run the application:
   - **Windows**:
     ```powershell
     .\gradlew.bat run
     ```
   - **Linux/macOS**:
     ```bash
     ./gradlew run
     ```

## Usage Guide

1. **Load Index**:
   - Click **Browse...** to select the folder *containing* your index files (e.g., `segments_N`).
   - Click **Open Index**.

2. **Browse Content**:
   - Click **Show All** to list documents starting from ID 0.
   - Use **Next 50** and **Prev 50** to navigate through the index.

3. **Search**:
   - Enter a query in the text box (e.g., `title:book` or just `book` to search all fields).
   - Press **Search** or Enter.
   - The results table will show the document ID, score, and values for detected fields.

4. **View Details**:
   - Double-click any row in the table to open a popup showing **all fields** and their values for that specific document.

5. **Check Stats**:
   - Click **Index Info** to see the total number of documents, deleted docs, and a list of all detected fields in the index.

## Troubleshooting

- **"No index loaded"**: Verify that the selected folder actually contains Lucene index files.
- **Zero Results**: If searching yields no results for known terms, check "Index Info" to ensure fields are being detected correctly. The app uses `FieldInfos` to find all field names.
