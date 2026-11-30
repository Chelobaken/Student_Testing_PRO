package org.santayn.skillcheck.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * План презентации прямо из текста статьи — без языковой модели, поэтому текст не пересказывается,
 * а переносится: разделы статьи становятся слайдами, списки — тезисами, нумерованные шаги — слайдом-процессом,
 * таблицы — таблицами. Длинный раздел продолжается на следующем слайде.
 *
 * <p>Режим «половина»: списки и таблицы переносятся целиком, из каждого абзаца — первая половина предложений
 * (полный текст абзаца уходит в заметки докладчика). Режим «весь текст» переносит всё.
 *
 * <p>Источник — то, что собирает {@code PresentationOutlineService.collectSource}: Markdown статьи и текст
 * прикреплённых файлов. У текста из DOCX/PDF заголовков «#» нет — заголовком считается короткая отдельная
 * строка без знака препинания в конце.
 */
final class ArticleSlideBuilder {

    static final int MAX_ITEMS = 5;
    /** Текста на слайде не больше этого: так рядом остаётся место для картинки. */
    static final int MAX_CHARS = 420;
    static final int MAX_BULLET = 300;
    static final int MAX_TABLE_ROWS = 7;
    static final int MAX_SLIDES = 60;
    /** Подпись к таблице или шагам — не длиннее этого. */
    static final int MAX_CAPTION = 200;
    static final int MAX_CODE_LINES = 10;
    /** Сколько текста может стоять над примером кода. */
    static final int MAX_TEXT_WITH_CODE = 260;

    private static final Pattern LIST_ITEM = Pattern.compile("^\\s*([-*•–—▪●]|\\d{1,2}[.)])\\s+(.+)$");
    private static final Pattern NUMBERED = Pattern.compile("^\\s*\\d{1,2}[.)]\\s+.+$");
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?…])\\s+(?=[«\"(\\p{Lu}\\d])");

    private final ObjectMapper json;
    private final boolean full;
    private final ArrayNode slides;

    private ArticleSlideBuilder(ObjectMapper json, boolean full) {
        this.json = json;
        this.full = full;
        this.slides = json.createArrayNode();
    }

    /**
     * @param source материалы статьи: разделы «## Описание», «## Текст статьи», «## Файл «…»»
     * @param full   true — весь текст, false — не меньше половины
     */
    static ObjectNode build(ObjectMapper json, String title, String source, boolean full) {
        ArticleSlideBuilder builder = new ArticleSlideBuilder(json, full);
        Parsed parsed = parse(source, title);
        for (Section section : parsed.sections()) {
            builder.addSection(section);
        }
        ObjectNode outline = json.createObjectNode();
        outline.put("title", AiText.truncate(title, 120));
        outline.put("subtitle", AiText.truncate(parsed.description() == null ? "" : parsed.description(), 160));
        ArrayNode limited = json.createArrayNode();
        for (int i = 0; i < builder.slides.size() && i < MAX_SLIDES; i++) {
            limited.add(builder.slides.get(i));
        }
        outline.set("slides", limited);
        return outline;
    }

    // ------------------------------------------------------------------ разбор

    record Block(String kind, List<String> items, List<List<String>> rows) {
        static Block of(String kind, List<String> items) {
            return new Block(kind, items, List.of());
        }
    }

    record Section(String title, int level, List<Block> blocks) {
    }

    record Parsed(String description, List<Section> sections) {
    }

    static Parsed parse(String source, String articleTitle) {
        List<Section> sections = new ArrayList<>();
        String description = null;
        String[] lines = source.replace("\r\n", "\n").split("\n", -1);
        Section current = null;
        boolean inDescription = false;
        boolean inCode = false;
        StringBuilder code = new StringBuilder();
        StringBuilder paragraph = new StringBuilder();
        List<String> list = new ArrayList<>();
        boolean listNumbered = false;
        List<List<String>> table = new ArrayList<>();
        StringBuilder descriptionText = new StringBuilder();

        for (int index = 0; index < lines.length; index++) {
            String raw = lines[index];
            String line = raw.trim();
            if (line.startsWith("```")) {
                if (inCode) {
                    if (current != null && !code.isEmpty()) {
                        current.blocks().add(Block.of("code", List.of(code.toString().strip())));
                    }
                    code.setLength(0);
                }
                inCode = !inCode;
                continue;
            }
            if (inCode) {
                code.append(raw).append('\n');
                continue;
            }
            // маркеры разделов источника
            if (line.equals("## Описание")) {
                inDescription = true;
                continue;
            }
            if (line.equals("## Текст статьи") || line.startsWith("## Файл «")) {
                inDescription = false;
                continue;
            }
            if (inDescription) {
                if (!line.isEmpty()) {
                    descriptionText.append(descriptionText.isEmpty() ? "" : " ").append(line);
                }
                continue;
            }

            boolean blank = line.isEmpty();
            boolean heading = line.startsWith("#") || isPlainHeading(lines, index);
            boolean tableLine = line.startsWith("|");
            Matcher item = LIST_ITEM.matcher(raw);
            boolean listLine = !tableLine && item.matches();

            // закрываем накопленные блоки, если начинается другой вид текста
            if (current == null && !blank && !heading) {
                current = newSection(sections, articleTitle, 2);
            }
            if (current != null && (blank || heading || tableLine || listLine) && !paragraph.isEmpty()) {
                current.blocks().add(Block.of("para", List.of(paragraph.toString().strip())));
                paragraph.setLength(0);
            }
            if (current != null && (blank || heading || !listLine) && !list.isEmpty()
                    && !(raw.startsWith("  ") && !blank && !heading && !tableLine)) {
                current.blocks().add(Block.of(listNumbered ? "steps" : "bullets", List.copyOf(list)));
                list.clear();
            }
            if (current != null && !tableLine && !table.isEmpty()) {
                current.blocks().add(new Block("table", List.of(), List.copyOf(table)));
                table.clear();
            }
            if (blank) {
                continue;
            }
            if (heading) {
                String text = PresentationOutlineService.cleanTitle(line.replaceFirst("^#+", ""));
                int level = line.startsWith("#") ? line.length() - line.replaceFirst("^#+", "").length() : 2;
                if (text != null && !text.isEmpty()) {
                    current = new Section(text, Math.min(level, 4), new ArrayList<>());
                    sections.add(current);
                }
                continue;
            }
            if (tableLine) {
                List<String> cells = PresentationOutlineService.pipeCells(line).stream()
                        .map(PresentationOutlineService::cleanText).toList();
                if (!cells.isEmpty() && !cells.stream().allMatch(cell -> cell.matches(":?-{2,}:?"))) {
                    table.add(cells);
                }
                continue;
            }
            if (listLine) {
                listNumbered = list.isEmpty() ? NUMBERED.matcher(raw).matches() : listNumbered;
                list.add(PresentationOutlineService.cleanText(item.group(2)));
                continue;
            }
            if (!list.isEmpty() && raw.startsWith("  ")) {
                // продолжение пункта списка на следующей строке
                int last = list.size() - 1;
                list.set(last, list.get(last) + " " + PresentationOutlineService.cleanText(line));
                continue;
            }
            paragraph.append(paragraph.isEmpty() ? "" : " ").append(PresentationOutlineService.cleanText(line.replaceFirst("^>\\s*", "")));
        }
        if (current != null) {
            if (!paragraph.isEmpty()) {
                current.blocks().add(Block.of("para", List.of(paragraph.toString().strip())));
            }
            if (!list.isEmpty()) {
                current.blocks().add(Block.of(listNumbered ? "steps" : "bullets", List.copyOf(list)));
            }
            if (!table.isEmpty()) {
                current.blocks().add(new Block("table", List.of(), List.copyOf(table)));
            }
        }
        if (!descriptionText.isEmpty()) {
            description = descriptionText.toString();
        }
        return new Parsed(description, sections);
    }

    private static Section newSection(List<Section> sections, String title, int level) {
        Section section = new Section(title, level, new ArrayList<>());
        sections.add(section);
        return section;
    }

    /** Строка текста из DOCX/PDF — заголовок: короткая, отдельная, с заглавной буквы, без точки в конце. */
    static boolean isPlainHeading(String[] lines, int index) {
        String line = lines[index].trim();
        if (line.isEmpty() || line.startsWith("#") || line.startsWith("|") || LIST_ITEM.matcher(lines[index]).matches()
                || line.length() > 90 || line.length() < 3) {
            return false;
        }
        String previous = index == 0 ? "" : lines[index - 1].trim();
        boolean blankBefore = previous.isEmpty() || previous.equals("## Текст статьи") || previous.startsWith("## Файл «");
        boolean blankAfter = index + 1 >= lines.length || lines[index + 1].trim().isEmpty();
        char first = line.charAt(0);
        char last = line.charAt(line.length() - 1);
        return blankBefore && blankAfter && (Character.isUpperCase(first) || Character.isDigit(first))
                && ".,;:!?…»\")".indexOf(last) < 0 && line.split("\\s+").length <= 12;
    }

    // ------------------------------------------------------------------ слайды

    private void addSection(Section section) {
        if (section.blocks().isEmpty()) {
            // заголовок без текста (раздел с подразделами) — титул раздела
            slides.add(slide("section", section.title()));
            return;
        }
        List<String> bullets = new ArrayList<>();
        StringBuilder notes = new StringBuilder();
        String title = section.title();
        int part = 0;
        ObjectNode structured = null;
        for (Block block : section.blocks()) {
            switch (block.kind()) {
                case "para" -> {
                    String text = block.items().get(0);
                    List<String> sentences = sentences(text);
                    List<String> kept = full ? sentences : sentences.subList(0, (sentences.size() + 1) / 2);
                    if (kept.size() < sentences.size()) {
                        notes.append(text).append('\n');
                    }
                    bullets.addAll(chunks(String.join(" ", kept)));
                }
                case "bullets" -> bullets.addAll(block.items());
                case "steps" -> {
                    if (fitsProcess(block.items())) {
                        String lead = takeLead(bullets);
                        part = flush(title, bullets, notes, part);
                        ObjectNode process = slide("process", title + (part > 0 ? " (продолжение)" : ""));
                        ArrayNode steps = process.putArray("steps");
                        block.items().forEach(steps::add);
                        if (lead != null) {
                            process.putArray("bullets").add(lead);
                        }
                        slides.add(process);
                        structured = process;
                        part++;
                    } else {
                        for (int i = 0; i < block.items().size(); i++) {
                            bullets.add((i + 1) + ". " + block.items().get(i));
                        }
                    }
                }
                case "table" -> {
                    String lead = takeLead(bullets);
                    part = flush(title, bullets, notes, part);
                    structured = addTable(title, block.rows(), lead);
                    part++;
                }
                case "code" -> {
                    String code = block.items().get(0);
                    if (fitsSlide(code)) {
                        part = flush(title, bullets, notes, part);
                        ObjectNode last = slides.isEmpty() ? null : (ObjectNode) slides.get(slides.size() - 1);
                        if (part > 0 && last != null && "bullets".equals(last.path("layout").asText())
                                && last.path("code").asText("").isEmpty() && bulletChars(last) <= MAX_TEXT_WITH_CODE) {
                            last.put("code", code);
                        } else {
                            ObjectNode slide = slide("bullets", title + (part > 0 ? " (продолжение)" : ""));
                            slide.put("code", code);
                            slides.add(slide);
                            part++;
                        }
                    } else {
                        notes.append("Пример:\n").append(code).append('\n');
                    }
                }
                default -> {
                }
            }
        }
        // короткий вывод после шагов или таблицы — пояснение на том же слайде, а не отдельный слайд
        if (structured != null && structured == slides.get(slides.size() - 1)
                && structured.path("bullets").isEmpty() && bullets.size() == 1 && bullets.get(0).length() <= MAX_CAPTION) {
            structured.putArray("bullets").add(bullets.remove(0));
        }
        flush(title, bullets, notes, part);
    }

    /** Одна короткая фраза перед таблицей или шагами («Длина важнее сложности.») — подпись к ним. */
    private static String takeLead(List<String> bullets) {
        if (bullets.size() == 1 && bullets.get(0).length() <= MAX_CAPTION) {
            return bullets.remove(0);
        }
        return null;
    }

    /** Накопленные тезисы раскладываются по слайдам: не больше MAX_ITEMS пунктов и MAX_CHARS символов. */
    private int flush(String title, List<String> bullets, StringBuilder notes, int part) {
        if (bullets.isEmpty()) {
            if (!notes.isEmpty() && !slides.isEmpty()) {
                appendNotes((ObjectNode) slides.get(slides.size() - 1), notes.toString());
                notes.setLength(0);
            }
            return part;
        }
        for (List<String> page : paginate(bullets)) {
            addBullets(title, page, part++);
        }
        if (!notes.isEmpty()) {
            appendNotes((ObjectNode) slides.get(slides.size() - 1), notes.toString());
            notes.setLength(0);
        }
        bullets.clear();
        return part;
    }

    /**
     * Раскладка тезисов по слайдам: сначала считается, сколько слайдов нужно при лимитах MAX_ITEMS и MAX_CHARS,
     * затем текст распределяется между ними поровну — без «продолжения» из одной строки.
     */
    static List<List<String>> paginate(List<String> bullets) {
        List<List<String>> greedy = greedy(bullets, MAX_ITEMS, MAX_CHARS);
        int pages = greedy.size();
        if (pages <= 1) {
            return greedy;
        }
        int total = bullets.stream().mapToInt(String::length).sum();
        for (int items = (bullets.size() + pages - 1) / pages; items <= MAX_ITEMS; items++) {
            for (int chars = total / pages; chars < MAX_CHARS; chars += 20) {
                List<List<String>> balanced = greedy(bullets, items, chars);
                if (balanced.size() <= pages) {
                    return balanced;
                }
            }
        }
        return greedy;
    }

    private static List<List<String>> greedy(List<String> bullets, int maxItems, int maxChars) {
        List<List<String>> pages = new ArrayList<>();
        List<String> page = new ArrayList<>();
        int chars = 0;
        for (String bullet : bullets) {
            if (!page.isEmpty() && (page.size() >= maxItems || chars + bullet.length() > maxChars)) {
                pages.add(page);
                page = new ArrayList<>();
                chars = 0;
            }
            page.add(bullet);
            chars += bullet.length();
        }
        if (!page.isEmpty()) {
            pages.add(page);
        }
        return pages;
    }

    private void addBullets(String title, List<String> items, int part) {
        ObjectNode slide = slide("bullets", title + (part > 0 ? " (продолжение)" : ""));
        ArrayNode bullets = slide.putArray("bullets");
        items.forEach(bullets::add);
        slides.add(slide);
    }

    private ObjectNode addTable(String title, List<List<String>> rows, String lead) {
        if (rows.size() < 2) {
            if (lead != null) {
                addBullets(title, new ArrayList<>(List.of(lead)), 0);
            }
            return null;
        }
        ObjectNode first = null;
        List<String> header = rows.get(0).subList(0, Math.min(5, rows.get(0).size()));
        List<List<String>> data = rows.subList(1, rows.size());
        for (int start = 0; start < data.size(); start += MAX_TABLE_ROWS) {
            ObjectNode slide = slide("table", title + (start > 0 ? " (продолжение)" : ""));
            if (first == null) {
                first = slide;
                if (lead != null) {
                    slide.putArray("bullets").add(lead);
                }
            }
            ObjectNode table = slide.putObject("table");
            ArrayNode columns = table.putArray("columns");
            header.forEach(columns::add);
            ArrayNode tableRows = table.putArray("rows");
            for (List<String> row : data.subList(start, Math.min(data.size(), start + MAX_TABLE_ROWS))) {
                ArrayNode cells = tableRows.addArray();
                for (int i = 0; i < header.size(); i++) {
                    cells.add(i < row.size() ? row.get(i) : "");
                }
            }
            slides.add(slide);
        }
        return first;
    }

    private ObjectNode slide(String layout, String title) {
        ObjectNode slide = json.createObjectNode();
        slide.put("layout", layout);
        slide.put("title", AiText.truncate(title, 120));
        slide.set("bullets", json.createArrayNode());
        slide.set("left", json.createObjectNode().put("title", "").set("bullets", json.createArrayNode()));
        slide.set("right", json.createObjectNode().put("title", "").set("bullets", json.createArrayNode()));
        slide.set("steps", json.createArrayNode());
        slide.set("table", json.createObjectNode().set("columns", json.createArrayNode()));
        ((ObjectNode) slide.path("table")).set("rows", json.createArrayNode());
        slide.put("notes", "");
        slide.put("code", "");
        slide.set("image", json.createObjectNode().put("mode", "none").put("query", "").put("prompt", ""));
        return slide;
    }

    private static void appendNotes(ObjectNode slide, String notes) {
        String existing = slide.path("notes").asText("");
        slide.put("notes", AiText.truncate((existing.isEmpty() ? "" : existing + "\n") + notes.strip(), 1500));
    }

    /** Пример кода на слайде: не больше MAX_CODE_LINES строк — длинный уходит в заметки докладчика. */
    static boolean fitsSlide(String code) {
        String[] lines = code.split("\n");
        return lines.length <= MAX_CODE_LINES && code.length() <= 480
                && java.util.Arrays.stream(lines).allMatch(line -> line.length() <= 70);
    }

    private static int bulletChars(JsonNode slide) {
        int chars = 0;
        for (JsonNode bullet : slide.path("bullets")) {
            chars += bullet.asText("").length();
        }
        return chars;
    }

    static boolean fitsProcess(List<String> steps) {
        return steps.size() >= 2 && steps.size() <= 6 && steps.stream().allMatch(step -> step.length() <= 110);
    }

    static List<String> sentences(String text) {
        List<String> result = new ArrayList<>();
        for (String sentence : SENTENCE_END.split(text.strip())) {
            if (!sentence.isBlank()) {
                result.add(sentence.strip());
            }
        }
        return result.isEmpty() ? List.of(text.strip()) : result;
    }

    /** Абзац длиннее MAX_BULLET делится на пункты по предложениям. */
    static List<String> chunks(String text) {
        if (text.length() <= MAX_BULLET) {
            return text.isBlank() ? List.of() : List.of(text);
        }
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String sentence : sentences(text)) {
            if (!current.isEmpty() && current.length() + sentence.length() + 1 > MAX_BULLET) {
                result.add(current.toString());
                current.setLength(0);
            }
            current.append(current.isEmpty() ? "" : " ").append(sentence);
        }
        if (!current.isEmpty()) {
            result.add(current.toString());
        }
        return result;
    }

    /** Доля текста статьи, попавшая на слайды (без заметок) — для проверки режима «половина». */
    static double coverage(String source, ObjectNode outline) {
        StringBuilder tables = new StringBuilder();
        outline.path("slides").forEach(slide -> {
            slide.path("table").path("columns").forEach(cell -> tables.append(' ').append(cell.asText("")));
            slide.path("table").path("rows").forEach(row -> row.forEach(cell -> tables.append(' ').append(cell.asText(""))));
        });
        String slideText = PresentationOutlineService.outlineText(withoutNotes(outline)) + tables;
        // код на слайды не переносится (он в заметках), описание — подзаголовок титульного слайда
        String prose = source.replaceAll("(?s)```.*?```", "")
                .replaceAll("(?s)## Описание\n.*?(?=\n## |$)", "")
                .replaceAll("(?m)^## (Текст статьи|Файл «.*»)$", "");
        int sourceLetters = letters(prose);
        return sourceLetters == 0 ? 1 : Math.min(1.0, (double) letters(slideText) / sourceLetters);
    }

    private static ObjectNode withoutNotes(ObjectNode outline) {
        ObjectNode copy = outline.deepCopy();
        copy.path("slides").forEach(slide -> ((ObjectNode) slide).put("notes", ""));
        copy.put("subtitle", "");
        return copy;
    }

    private static int letters(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetterOrDigit(text.charAt(i))) {
                count++;
            }
        }
        return count;
    }
}
