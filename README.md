# PDF-to-Study-Notes Generator

## 1. Project Title
**PDF-to-Study-Notes Generator**

## 2. Project Overview
PDF-to-Study-Notes Generator is a 100% console-based Java application built with Maven, Apache PDFBox, Gson, and Java's built-in `HttpClient`. It helps students convert educational PDF documents into structured, beginner-friendly study materials—including summaries, organized important points, key definitions, interactive flashcards, practice questions, and document-grounded Q&A—and export them as `.md` or `.txt` files.

## 3. Problem Statement
Students frequently receive lengthy lecture slides, textbooks, and study handouts in PDF format. Manually reading every page, extracting definitions, creating flashcards, and writing self-test questions takes hours of preparation time before actual revision even begins.

## 4. Project Objectives
- Extract readable text reliably from single-page and multi-page PDF documents while safely handling invalid, empty, scanned, corrupted, or password-protected PDFs.
- Use Generative AI via Java `HttpClient` to transform extracted PDF text into clear, simple-English study materials grounded strictly in the uploaded document.
- Split large PDFs into manageable chunks and combine the results so long documents can still be processed.
- Provide an intuitive, terminal-only menu interface with interactive flashcard review and file export to Markdown (`.md`) or plain text (`.txt`).
- Enforce responsible AI practices: no hardcoded API keys, explicit missing-key setup instructions, document-grounded answers, and clear verification notices.

## 5. Features
1. **PDF Upload & Text Extraction (`PDFService`)**
   - Validates file existence, `.pdf` extension, and `%PDF-` signature.
   - Displays file name, page count, file size, word count, and character count.
   - Gracefully handles empty files, 0-page PDFs, scanned/image-only PDFs (no extractable text), corrupted files, and password-protected PDFs.
2. **Automatic PDF Summarization (`SummaryService`)**
   - Produces a simple-English summary (Overview, Main Ideas, Key Takeaway) grounded in the uploaded PDF.
3. **Important Points Generation (`SummaryService`)**
   - Organizes content into **Important Topics**, **Key Concepts**, **Important Definitions**, **Main Explanations**, and **Important Facts**.
4. **Key Definitions Glossary (`SummaryService`)**
   - Extracts key terms and student-friendly definitions strictly supported by the PDF.
5. **Interactive Flashcard Generation (`FlashcardService`)**
   - Generates `Question` + `Answer` flashcards and displays them one by one in the console (press Enter to reveal answer, or type `all` / `q`).
6. **Practice Questions Generation (`QuestionService`)**
   - Generates **5 short-answer questions** (with sample answers), **5 multiple-choice questions** (`A`–`D`), and a **Multiple-Choice Answer Key**.
7. **Ask Questions About PDF (`QuestionService`)**
   - Answers student questions using only the uploaded PDF content.
   - Displays `"Sorry, the answer is not available in the uploaded document."` when the answer is not present in the PDF.
8. **Save Study Notes (`FileService`)**
   - Saves all notes or selected sections (Summary, Important Points, Definitions, Flashcards, Practice Questions) as `.md` or `.txt` files in the `output/` folder.
9. **View Uploaded PDF Information (`ConsoleMenu`)**
   - Displays active PDF metadata and generation status for each note type.

## 6. Technologies Used
- **Language:** Java 17+ (compiled with `--release 17`)
- **Build Tool:** Apache Maven
- **PDF Processing:** Apache PDFBox (`3.0.3`)
- **JSON Processing:** Google Gson (`2.11.0`)
- **AI HTTP Integration:** `java.net.http.HttpClient`
- **Testing:** JUnit 5 (`junit-jupiter 5.11.4`)

## 7. System Requirements
- **Java Development Kit (JDK):** Java 17 or higher
- **Apache Maven:** 3.6.3 or higher
- **Operating System:** Windows, macOS, or Linux (console/terminal)
- **Internet Connection & API Key:** Required only when invoking live Generative AI APIs (Google Gemini or OpenAI-compatible endpoints)

## 8. Installation Instructions
1. Open the project folder (`PDF Reader`) in **Google Antigravity** (or any terminal).
2. Verify Java 17+ and Maven are available:
   ```powershell
   java -version
   mvn -version
   ```
3. Build the project and download dependencies:
   ```powershell
   mvn clean compile
   ```

## 9. Maven Dependency Setup
The project's `pom.xml` configures:
- `org.apache.pdfbox:pdfbox:3.0.3` — PDF loading (`Loader.loadPDF`) and text extraction (`PDFTextStripper`).
- `com.google.code.gson:gson:2.11.0` — Building JSON payloads and parsing AI API responses.
- `org.junit.jupiter:junit-jupiter:5.11.4` (`test` scope) — Unit and HTTP integration testing.
- `org.codehaus.mojo:exec-maven-plugin:3.5.0` — Running `com.studynotes.Main` directly via `mvn exec:java`.

## 10. API Key Configuration
API keys are **never hardcoded**. Configure your AI provider and key using environment variables before running the application:

### Option A: Google Gemini (Default)
- **Windows PowerShell:**
  ```powershell
  $env:GEMINI_API_KEY="your-gemini-api-key"
  ```
- **Windows Command Prompt (CMD):**
  ```cmd
  set GEMINI_API_KEY=your-gemini-api-key
  ```
- **macOS / Linux:**
  ```bash
  export GEMINI_API_KEY="your-gemini-api-key"
  ```

### Option B: OpenAI or OpenAI-Compatible API
- **Windows PowerShell:**
  ```powershell
  $env:AI_PROVIDER="openai"
  $env:AI_API_KEY="your-openai-api-key"
  ```
- **macOS / Linux:**
  ```bash
  export AI_PROVIDER="openai"
  export AI_API_KEY="your-openai-api-key"
  ```

### Option C: Local Ollama (No API Key Required)
1. Install/start [Ollama](https://ollama.com/) and pull a fast local model:
   ```powershell
   ollama pull llama3.2:1b
   ```
2. Run the app normally (`.\run.ps1`). When no API key is configured, the app automatically detects your running local Ollama model—or set `$env:AI_PROVIDER="ollama"` explicitly.

### Optional Configuration Variables
| Variable | Description | Default |
|---|---|---|
| `AI_PROVIDER` | AI backend (`gemini`, `openai`, or `ollama`) | `gemini` (auto-falls back to local `ollama` if available) |
| `AI_API_KEY` | Primary API key (not needed for `ollama`; falls back to `GEMINI_API_KEY` or `OPENAI_API_KEY`) | *(none)* |
| `AI_MODEL` | Model identifier | `gemini-2.5-flash` / `gpt-4o-mini` / `llama3.2:1b` |
| `AI_API_ENDPOINT` | Full API endpoint URL | Gemini / OpenAI / `http://localhost:11434/v1/chat/completions` |

> **Note:** If no API key is configured, the application starts normally so you can upload and inspect PDFs, and displays clear setup instructions when an AI option is chosen.

## 11. How to Compile and Execute
### Compile and Run Unit Tests
```powershell
mvn test
```

### Build Runnable JAR and Launch Instantly (Recommended)
```powershell
mvn package
java -jar target/pdf-to-study-notes-generator-1.0.0.jar
```
Or on Windows PowerShell, use the quick launcher (auto-detects Java and launches the JAR in under a second):
```powershell
.\run.ps1
```

### Run Directly via Maven
```powershell
mvn exec:java
```

## 12. Sample Console Output
Below is an excerpt from running the application with the included sample document [`samples/sample_cell_biology.pdf`](samples/sample_cell_biology.pdf):

```text
========================================
     PDF-TO-STUDY-NOTES GENERATOR
========================================
AI Provider : gemini
AI Model    : gemini-2.5-flash
API Key     : NOT CONFIGURED (set GEMINI_API_KEY or AI_API_KEY to use AI features)
Notice      : Avoid uploading confidential/personal PDFs and always
              verify AI-generated notes against your original PDF.

========================================
       PDF-TO-STUDY-NOTES GENERATOR
========================================
Active PDF: None uploaded yet

1. Upload PDF
2. Generate Summary
3. Generate Important Points
4. Generate Definitions
5. Generate Flashcards
6. Generate Practice Questions
7. Ask Questions About PDF
8. Save Study Notes
9. View Uploaded PDF Information
10. Exit

Enter your choice: 1

Enter the complete PDF file path: samples/sample_cell_biology.pdf

[Success] PDF loaded and text extracted!
File Name   : sample_cell_biology.pdf
Total Pages : 2
File Size   : 1.64 KB
Word Count  : 175
Characters  : 1232
Reminder    : AI-generated study notes should be checked against the original PDF.

Enter your choice: 9

========================================
       UPLOADED PDF INFORMATION
========================================
File Name         : sample_cell_biology.pdf
Full Path         : ...\samples\sample_cell_biology.pdf
File Size         : 1.64 KB
Total Pages       : 2
Word Count        : 175
Character Count   : 1232

Generated Notes Status:
  Summary           : [Not generated]
  Important Points  : [Not generated]
  Definitions       : [Not generated]
  Flashcards        : [Not generated]
  Practice Questions: [Not generated]
```

## 13. Testing Details
### Automated JUnit 5 Suite (`mvn test`)
All **27** automated tests executed and passed (`0` failures, `0` errors, `0` skipped):
- **`PDFServiceTest` (10 tests):** Multi-page PDF extraction, quoted path handling, missing/null/directory paths, non-PDF extension rejection, 0-byte file, 0-page PDF, blank/scanned PDF without text, corrupted PDF, password-protected PDF.
- **`StudyNotesServicesTest` (9 tests):** Missing API key setup instructions, OpenAI & Ollama env configuration, Gemini & OpenAI JSON response parsing, large-text chunking & keyword selection, parallel chunk execution order, summary/important points/definitions generation (stubbed AI), flashcard parsing & formatting, practice questions & document Q&A fallback message.
- **`FileServiceTest` (3 tests):** Saving all sections to `.md`, saving single section to `.txt` with filename sanitization, rejecting save when section has not been generated.
- **`AIServiceHttpTest` (5 tests):** Real `HttpClient` requests against a local embedded `HttpServer` covering HTTP 200 Gemini success, Ollama keyless request success, `/api/tags` local Ollama auto-detection, HTTP 401 authentication failure, and blank AI response handling.

### Manual Testing Record (with `samples/sample_cell_biology.pdf`)
| Test Case | Test Input | Expected Output | Actual Output | Result |
|---|---|---|---|---|
| Generate notes before upload | Menu choice `2` before uploading a PDF | Blocks generation and prompts user to upload a PDF first | `[Notice] No PDF is currently uploaded. Please select Option 1 (Upload PDF) first.` | Pass |
| Invalid menu choice | Menu choice `99` | Displays validation error and re-shows menu without crashing | `[Error] Invalid choice '99'. Please enter a number between 1 and 10.` | Pass |
| Non-existent PDF path | Option `1`, path `missing.pdf` | Displays file not found error and returns to menu | `[PDF Error] File not found: ...\missing.pdf` | Pass |
| Valid sample PDF upload | Option `1`, path `samples/sample_cell_biology.pdf` | Extracts text and displays file name, 2 pages, size, word/char count | Loaded `sample_cell_biology.pdf` (2 pages, 1.64 KB, 175 words, 1232 characters) | Pass |
| View PDF information | Option `9` after uploading sample PDF | Displays active PDF metadata and generation statuses | Displayed metadata and `[Not generated]` status for all 5 note sections | Pass |
| AI feature without API key | Option `2` with no API key configured | Does not fake AI output; displays API key setup instructions | `[AI Error] AI API key is not configured.` with PowerShell/CMD/Linux setup steps | Pass |
| Save before generating notes | Option `8` before generating any notes | Informs user to generate at least one section first | `[Info] You have not generated any study notes yet...` | Pass |
| Clean application exit | Menu choice `10` | Prints farewell message and terminates cleanly (exit code `0`) | `Thank you for using PDF-to-Study-Notes Generator. Happy studying!` | Pass |

## 14. Limitations
- **Scanned / Image-Only PDFs:** Apache PDFBox extracts embedded text layers; scanned PDFs containing only images require external OCR preprocessing before upload.
- **Live AI Dependency:** Summary, Important Points, Definitions, Flashcards, Practice Questions, and Q&A require a valid Generative AI API key and internet access (or a compatible local endpoint such as Ollama via `AI_API_ENDPOINT`).
- **Large Document Latency:** Very large textbooks are split into chunks (`24,000` characters per chunk) and processed in parallel (up to `4` concurrent sections), though multi-section documents still require multiple API calls.
- **In-Memory Session:** Generated notes are stored for the current console session; use **Option 8 (Save Study Notes)** before exiting to keep them permanently.

## 15. Future Enhancements
- Add optional OCR integration (e.g., Tess4J / Tesseract) for scanned image-based PDFs.
- Support saving and reloading flashcard decks in JSON/CSV (Anki-compatible) format.
- Track quiz scores interactively when students answer multiple-choice practice questions in the console.
- Add retry-with-backoff for transient HTTP `429` rate limits and support reading `.env` files automatically.
