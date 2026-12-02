# Design

In `MarkdownWriter.kt`, emit `<a id="<unique-id>"></a>` before each heading (unique ids are already used for the file-name hash, so they are available). The Links section is rendered from the same see-also/ref data used elsewhere, combining relative spec links and external URLs in one list.
