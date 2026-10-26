# Local OCR regression samples

These JSON files are the actual bundled ML Kit Chinese OCR output (text and bounding boxes) collected before the parser repair. They are not manually reconstructed OCR results. `ShoppingReceiptTest` replays these lines through the production layout parser and draft preparation.

The original uploaded images were also rerun in an Android emulator with Wi-Fi and mobile data disabled, using `ReceiptImageInstrumentation`, the bundled recognizer, `LocalOcr.extract`, and `RecognitionDrafts.prepare`. No ledger database is written by this image test. Local QA reports are in `build/qa/local-ocr-fixed/`.

| Sample | Date at read time 2026-10-26 | Shop | Paid amount |
| --- | --- | --- | --- |
| image-2 | 2026-10-24 | Rigurgito家居用品 | 49.00 |
| image-3 | 2026-10-24 | 皮宝旗舰店 | 3.73 |
| image-4 | 2026-10-23 | 琉光表带 | 6.90 |

Image 2 has no reliable product name. Image 3 keeps the OCR-truncated title and 5g specification. Image 4 keeps native OCR character mistakes (for example 手坏) and its title/specifications. Category and note remain empty. Month/day-only dates use the year of the captured read timestamp, and absent dates use that captured local date.

For a real-image test, install debug and androidTest builds only on a test emulator, copy the image into the test app private files directory, and use the instrumentation arguments `image_path`, `read_at` and optional `expected_amount`, `expected_date`, `expected_shop`, `expected_product`. The report is `files/sample-ocr-report.json`; the runner fails if an explicitly provided expectation differs.
