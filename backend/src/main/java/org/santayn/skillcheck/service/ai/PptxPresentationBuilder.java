package org.santayn.skillcheck.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.poi.sl.usermodel.Placeholder;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.sl.usermodel.ShapeType;
import org.apache.poi.sl.usermodel.TableCell;
import org.apache.poi.sl.usermodel.TextParagraph;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFAutoShape;
import org.apache.poi.xslf.usermodel.XSLFNotes;
import org.apache.poi.xslf.usermodel.XSLFPictureData;
import org.apache.poi.xslf.usermodel.XSLFPictureShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTable;
import org.apache.poi.xslf.usermodel.XSLFTableCell;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.apache.poi.xslf.usermodel.XSLFTextParagraph;
import org.apache.poi.xslf.usermodel.XSLFTextRun;
import org.apache.poi.xslf.usermodel.XSLFTextShape;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Собирает PPTX 16:9 по плану презентации в фирменных цветах (тема «Бизнес»: синий #2E54DC,
 * тёмно-синий #0A1A3F, зелёный акцент #11D56B). Шаблон не нужен — фигуры рисуются кодом.
 */
public class PptxPresentationBuilder {

    static final double WIDTH = 960;
    static final double HEIGHT = 540;
    private static final double MARGIN = 48;

    private static final Color PRIMARY = new Color(0x2E54DC);
    private static final Color DARK = new Color(0x0A1A3F);
    private static final Color ACCENT = new Color(0x11D56B);
    private static final Color SOFT = new Color(0xF1F6FF);
    private static final Color TEXT = new Color(0x1B2A4A);
    private static final Color MUTED = new Color(0x5B6B8C);
    private static final Color ON_PRIMARY_SOFT = new Color(0xCFE0FF);
    private static final String FONT = "Arial";
    private static final String CODE_FONT = "Consolas";
    private static final Color CODE_TEXT = new Color(0xE6EDF7);

    private final XMLSlideShow slideShow = new XMLSlideShow();
    private final String presentationTitle;
    private int slideNumber;

    private PptxPresentationBuilder(String presentationTitle) {
        this.presentationTitle = presentationTitle;
        slideShow.setPageSize(new Dimension((int) WIDTH, (int) HEIGHT));
    }

    /**
     * @param outline план: title, subtitle, slides[] (см. PresentationOutlineService)
     * @param images  картинки слайдов по индексу слайда
     */
    public static Result build(JsonNode outline, Map<Integer, SlideImage> images, boolean withPdf) throws IOException {
        String title = textOr(outline.path("title"), "Презентация");
        PptxPresentationBuilder builder = new PptxPresentationBuilder(title);
        builder.titleSlide(title, textOr(outline.path("subtitle"), ""));
        int index = 0;
        for (JsonNode slide : outline.path("slides")) {
            SlideImage image = images.get(index);
            if (hasContent(slide, image)) {
                builder.contentSlide(slide, image);
            }
            index++;
        }
        try (XMLSlideShow show = builder.slideShow) {
            ByteArrayOutputStream pptx = new ByteArrayOutputStream();
            show.write(pptx);
            byte[] pdf = withPdf ? renderPdf(show) : null;
            return new Result(pptx.toByteArray(), pdf, show.getSlides().size());
        }
    }

    /**
     * Есть ли на слайде что показать. Слайд, задуманный «под картинку» без текста, остаётся пустым,
     * если подходящей картинки не нашлось, — такой не собираем. Титул раздела — только заголовок, он нужен.
     */
    static boolean hasContent(JsonNode slide, SlideImage image) {
        String layout = slide.path("layout").asText("bullets");
        if ("section".equals(layout) || image != null) {
            return true;
        }
        return switch (layout) {
            case "process" -> !strings(slide.path("steps")).isEmpty();
            case "table" -> !strings(slide.path("table").path("columns")).isEmpty();
            case "two_columns" -> !strings(slide.path("left").path("bullets")).isEmpty()
                    || !strings(slide.path("right").path("bullets")).isEmpty();
            default -> !strings(slide.path("bullets")).isEmpty() || !slide.path("code").asText("").isBlank();
        };
    }

    private void titleSlide(String title, String subtitle) {
        XSLFSlide slide = newSlide(PRIMARY);
        rect(slide, 0, 0, 14, HEIGHT, ACCENT);
        text(slide, MARGIN + 12, 170, WIDTH - 2 * MARGIN - 12, 140, title, fitSize(title, 44, 28, 60), Color.WHITE, true);
        if (!subtitle.isBlank()) {
            text(slide, MARGIN + 12, 320, WIDTH - 2 * MARGIN - 12, 80, subtitle, 22, ON_PRIMARY_SOFT, false);
        }
    }

    private void contentSlide(JsonNode slide, SlideImage image) {
        String layout = slide.path("layout").asText("bullets");
        String title = textOr(slide.path("title"), "");
        XSLFSlide target;
        switch (layout) {
            case "section" -> {
                target = newSlide(DARK);
                rect(target, MARGIN, 300, 120, 6, ACCENT);
                text(target, MARGIN, 170, WIDTH - 2 * MARGIN, 120, title, fitSize(title, 40, 28, 50), Color.WHITE, true);
            }
            case "quote" -> {
                target = newSlide(Color.WHITE);
                header(target, title);
                rect(target, MARGIN, 140, 8, 280, ACCENT);
                String quote = firstOr(slide.path("bullets"), title);
                XSLFTextBox box = text(target, MARGIN + 32, 140, WIDTH - 2 * MARGIN - 32, 280, quote,
                        fitSize(quote, 28, 18, 160), TEXT, false);
                box.getTextParagraphs().forEach(paragraph -> paragraph.getTextRuns().forEach(run -> run.setItalic(true)));
                footer(target);
            }
            case "two_columns" -> {
                target = newSlide(Color.WHITE);
                header(target, title);
                double columnWidth = (WIDTH - 2 * MARGIN - 24) / 2;
                column(target, MARGIN, columnWidth, slide.path("left"));
                column(target, MARGIN + columnWidth + 24, columnWidth, slide.path("right"));
                footer(target);
            }
            case "process" -> {
                target = newSlide(Color.WHITE);
                header(target, title);
                String caption = caption(slide);
                process(target, strings(slide.path("steps")), caption.isEmpty() ? 200 : 150);
                if (!caption.isEmpty()) {
                    text(target, MARGIN, 345, WIDTH - 2 * MARGIN, 130, caption,
                            bulletFontSize(List.of(caption), WIDTH - 2 * MARGIN, 130, 22), TEXT, false);
                }
                footer(target);
            }
            case "table" -> {
                target = newSlide(Color.WHITE);
                header(target, title);
                String caption = caption(slide);
                double top = 136;
                if (!caption.isEmpty()) {
                    int size = bulletFontSize(List.of(caption), WIDTH - 2 * MARGIN, 60, 20);
                    text(target, MARGIN, 128, WIDTH - 2 * MARGIN, 60, caption, size, TEXT, false);
                    top = 128 + 12 + textLinesHeight(caption, size, WIDTH - 2 * MARGIN);
                }
                table(target, slide.path("table"), top);
                footer(target);
            }
            default -> {
                target = newSlide(Color.WHITE);
                header(target, title);
                List<String> bullets = strings(slide.path("bullets"));
                String code = slide.path("code").asText("").strip();
                if (!code.isEmpty()) {
                    // пример кода — во всю ширину под текстом, картинка на таком слайде не нужна
                    double textHeight = bullets.isEmpty() ? 0 : 140;
                    bullets(target, MARGIN, 130, WIDTH - 2 * MARGIN, textHeight, bullets, TEXT);
                    code(target, code, 130 + textHeight + (bullets.isEmpty() ? 0 : 10), HEIGHT - 60);
                    footer(target);
                    notes(target, slide.path("notes").asText(""), null);
                    return;
                }
                double bodyWidth = image == null ? WIDTH - 2 * MARGIN : 520;
                bullets(target, MARGIN, 130, bodyWidth, 360, bullets, TEXT);
                if (image != null) {
                    picture(target, image.content(), new Rectangle2D.Double(MARGIN + 540, 130, WIDTH - 2 * MARGIN - 540, 340));
                }
                footer(target);
            }
        }
        notes(target, slide.path("notes").asText(""), image == null ? null : image.attribution());
    }

    private XSLFSlide newSlide(Color background) {
        XSLFSlide slide = slideShow.createSlide();
        // Фон — фигурой во весь слайд: заливку фона слайда не учитывает рендер POI (PDF-копия).
        rect(slide, 0, 0, WIDTH, HEIGHT, background);
        slideNumber++;
        return slide;
    }

    private void header(XSLFSlide slide, String title) {
        rect(slide, 0, 0, WIDTH, 8, PRIMARY);
        text(slide, MARGIN, 34, WIDTH - 2 * MARGIN, 76, title, fitSize(title, 30, 20, 70), DARK, true);
        rect(slide, MARGIN, 112, 64, 4, ACCENT);
    }

    private void footer(XSLFSlide slide) {
        text(slide, MARGIN, HEIGHT - 40, 600, 24, presentationTitle, 11, MUTED, false);
        XSLFTextBox number = text(slide, WIDTH - MARGIN - 80, HEIGHT - 40, 80, 24, String.valueOf(slideNumber), 11, MUTED, false);
        number.getTextParagraphs().forEach(paragraph -> paragraph.setTextAlign(TextParagraph.TextAlign.RIGHT));
    }

    private void column(XSLFSlide slide, double x, double width, JsonNode column) {
        XSLFAutoShape card = slide.createAutoShape();
        card.setShapeType(ShapeType.ROUND_RECT);
        card.setAnchor(new Rectangle2D.Double(x, 136, width, 344));
        card.setFillColor(SOFT);
        card.setLineColor(null);
        text(slide, x + 20, 150, width - 40, 40, textOr(column.path("title"), ""), 22, PRIMARY, true);
        bullets(slide, x + 20, 196, width - 40, 276, strings(column.path("bullets")), TEXT);
    }

    /** Пояснение к слайду-процессу или таблице: тезисы одним абзацем, если они короткие. */
    static String caption(JsonNode slide) {
        String text = String.join(" ", strings(slide.path("bullets"))).trim();
        return text.length() <= 320 ? text : "";
    }

    private static double textLinesHeight(String text, int size, double width) {
        return textLines(text, Math.max(10, (width - 28) / (size * 0.55))) * size * 1.2;
    }

    private void process(XSLFSlide slide, List<String> steps, double y) {
        if (steps.isEmpty()) {
            return;
        }
        int count = steps.size();
        double arrow = 28;
        double gap = 10;
        double boxWidth = (WIDTH - 2 * MARGIN - (count - 1) * (arrow + 2 * gap)) / count;
        double height = 170;
        // кегль — самый крупный, при котором влезает самый длинный шаг
        int fontSize = 20;
        for (String step : steps) {
            fontSize = Math.min(fontSize, bulletFontSize(List.of("0. " + step), boxWidth - 4, height - 20, 20));
        }
        for (int index = 0; index < count; index++) {
            double x = MARGIN + index * (boxWidth + arrow + 2 * gap);
            XSLFAutoShape box = slide.createAutoShape();
            box.setShapeType(ShapeType.ROUND_RECT);
            box.setAnchor(new Rectangle2D.Double(x, y, boxWidth, height));
            box.setFillColor(index % 2 == 0 ? PRIMARY : DARK);
            box.setLineColor(null);
            box.setWordWrap(true);
            box.setVerticalAlignment(org.apache.poi.sl.usermodel.VerticalAlignment.MIDDLE);
            box.clearText();
            XSLFTextParagraph paragraph = box.addNewTextParagraph();
            paragraph.setTextAlign(TextParagraph.TextAlign.CENTER);
            run(paragraph, (index + 1) + ". " + steps.get(index), fontSize, Color.WHITE, true);
            if (index < count - 1) {
                XSLFAutoShape connector = slide.createAutoShape();
                connector.setShapeType(ShapeType.RIGHT_ARROW);
                connector.setAnchor(new Rectangle2D.Double(x + boxWidth + gap, y + height / 2 - 14, arrow, 28));
                connector.setFillColor(ACCENT);
                connector.setLineColor(null);
            }
        }
    }

    /** Таблица: строка заголовков на синем, строки данных через одну на светлом фоне. */
    private void table(XSLFSlide slide, JsonNode table, double top) {
        List<String> columns = strings(table.path("columns"));
        if (columns.isEmpty()) {
            return;
        }
        List<List<String>> rows = new ArrayList<>();
        table.path("rows").forEach(row -> {
            List<String> cells = new ArrayList<>();
            for (int i = 0; i < columns.size(); i++) {
                cells.add(row.path(i).asText("").trim());
            }
            rows.add(cells);
        });
        // строки держим внутри слайда: над таблицей может стоять пояснение
        double available = HEIGHT - 50 - top;
        int fontSize = 13;
        double cellWidth = (WIDTH - 2 * MARGIN) / columns.size() - 16;
        List<List<String>> all = new ArrayList<>();
        all.add(columns);
        all.addAll(rows);
        for (int size : new int[]{22, 20, 18, 15, 13}) {
            double needed = 0;
            for (List<String> row : all) {
                int lines = 1;
                for (String cell : row) {
                    lines = Math.max(lines, textLines(cell, Math.max(4, (cellWidth + 28) / (size * 0.55))));
                }
                needed += lines * size * 1.2 + 14;
            }
            if (needed <= available) {
                fontSize = size;
                break;
            }
        }
        double width = WIDTH - 2 * MARGIN;
        // createTable(строк, столбцов) заполняет и сетку столбцов (tblGrid): без неё PowerPoint
        // считает файл повреждённым.
        XSLFTable shape = slide.createTable(rows.size() + 1, columns.size());
        fillTableRow(shape, 0, columns, PRIMARY, Color.WHITE, true, fontSize);
        for (int i = 0; i < rows.size(); i++) {
            fillTableRow(shape, i + 1, rows.get(i), i % 2 == 0 ? SOFT : Color.WHITE, TEXT, false, fontSize);
        }
        for (int i = 0; i < columns.size(); i++) {
            shape.setColumnWidth(i, width / columns.size());
        }
        shape.setAnchor(new Rectangle2D.Double(MARGIN, top, width, (fontSize + 30.0) * (rows.size() + 1)));
    }

    private static void fillTableRow(XSLFTable table, int rowIndex, List<String> cells, Color fill, Color color,
                                     boolean bold, int fontSize) {
        for (int column = 0; column < cells.size(); column++) {
            XSLFTableCell cell = table.getCell(rowIndex, column);
            cell.clearText();
            // a:bodyPr в тексте ячейки обязателен по схеме: POI его не создаёт, а PowerPoint без него
            // объявляет файл повреждённым
            var body = ((org.openxmlformats.schemas.drawingml.x2006.main.CTTableCell) cell.getXmlObject()).getTxBody();
            if (body.getBodyPr() == null) {
                body.addNewBodyPr();
            }
            cell.setFillColor(fill);
            cell.setVerticalAlignment(org.apache.poi.sl.usermodel.VerticalAlignment.MIDDLE);
            cell.setInsets(new org.apache.poi.sl.usermodel.Insets2D(4, 8, 4, 8));
            for (TableCell.BorderEdge edge : TableCell.BorderEdge.values()) {
                cell.setBorderColor(edge, new Color(0xD5DDF0));
                cell.setBorderWidth(edge, 1.0);
            }
            run(cell.addNewTextParagraph(), cells.get(column), fontSize, color, bold);
        }
    }

    private void bullets(XSLFSlide slide, double x, double y, double width, double height, List<String> items, Color color) {
        if (items.isEmpty()) {
            return;
        }
        // Кегль — самый крупный, при котором тезисы помещаются в рамку: мало текста — крупно,
        // много — мельче, но без пустого места под текстом.
        int fontSize = bulletFontSize(items, width, height, width < WIDTH - 2 * MARGIN - 1 ? 24 : 28);
        XSLFTextBox box = slide.createTextBox();
        box.setAnchor(new Rectangle2D.Double(x, y, width, height));
        box.setWordWrap(true);
        box.clearText();
        for (String item : items) {
            XSLFTextParagraph paragraph = box.addNewTextParagraph();
            java.util.regex.Matcher number = NUMBERED.matcher(item);
            if (number.lookingAt()) {
                // нумерованный пункт: номер вместо маркера, иначе получится «• 1.»
                paragraph.setBullet(false);
                paragraph.setLeftMargin(28.0);
                paragraph.setIndent(-28.0);
                paragraph.setSpaceAfter(40.0);
                run(paragraph, number.group(1) + " ", fontSize, PRIMARY, true);
                run(paragraph, item.substring(number.end()), fontSize, color, false);
                continue;
            }
            paragraph.setBullet(true);
            paragraph.setBulletCharacter("•");
            paragraph.setBulletFontColor(ACCENT);
            paragraph.setLeftMargin(22.0);
            paragraph.setIndent(-22.0);
            paragraph.setSpaceAfter(40.0);
            run(paragraph, item, fontSize, color, false);
        }
    }

    private static final java.util.regex.Pattern NUMBERED = java.util.regex.Pattern.compile("^(\\d{1,2}[.)])\\s+");
    private static final int[] BULLET_SIZES = {28, 26, 24, 22, 20, 18, 17, 16, 15, 14, 13};

    /** Оценка высоты текста по средней ширине буквы Arial (~0.55 кегля) — с запасом. */
    static int bulletFontSize(List<String> items, double width, double height, int max) {
        for (int size : BULLET_SIZES) {
            if (size > max) {
                continue;
            }
            double charsPerLine = Math.max(10, (width - 28) / (size * 0.55));
            int lines = 0;
            for (String item : items) {
                lines += textLines(item, charsPerLine);
            }
            double needed = lines * size * 1.2 + (items.size() - 1) * size * 1.2 * 0.4;
            if (needed <= height * 0.95) {
                return size;
            }
        }
        return BULLET_SIZES[BULLET_SIZES.length - 1];
    }

    /** Число строк при переносе по словам. */
    private static int textLines(String text, double charsPerLine) {
        int lines = 1;
        int current = 0;
        for (String word : text.split("\\s+")) {
            int length = word.length();
            if (current > 0 && current + 1 + length > charsPerLine) {
                lines++;
                current = length;
            } else {
                current += (current > 0 ? 1 : 0) + length;
            }
        }
        return lines;
    }

    /** Пример кода: моноширинный шрифт на тёмной плашке, кегль — по самой длинной строке и числу строк. */
    private void code(XSLFSlide slide, String code, double top, double bottom) {
        String[] lines = code.split("\n");
        int longest = 1;
        for (String line : lines) {
            longest = Math.max(longest, line.length());
        }
        double width = WIDTH - 2 * MARGIN;
        double available = bottom - top - 28;
        int size = (int) Math.min(20, Math.min(available / (lines.length * 1.3), (width - 40) / (longest * 0.62)));
        size = Math.max(10, size);
        double height = Math.min(bottom - top, lines.length * size * 1.3 + 28);
        XSLFAutoShape box = slide.createAutoShape();
        box.setShapeType(ShapeType.ROUND_RECT);
        box.setAnchor(new Rectangle2D.Double(MARGIN, top, width, height));
        box.setFillColor(DARK);
        box.setLineColor(null);
        box.setWordWrap(false);
        box.setInsets(new org.apache.poi.sl.usermodel.Insets2D(14, 20, 14, 20));
        box.clearText();
        for (String line : lines) {
            XSLFTextParagraph paragraph = box.addNewTextParagraph();
            XSLFTextRun run = paragraph.addNewTextRun();
            run.setText(line.isEmpty() ? " " : line);
            run.setFontFamily(CODE_FONT);
            run.setFontSize((double) size);
            run.setFontColor(CODE_TEXT);
        }
    }

    private void picture(XSLFSlide slide, byte[] content, Rectangle2D frame) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(content));
            if (image == null) {
                return;
            }
            PictureData.PictureType type = ImageGenerationService.isPng(content)
                    ? PictureData.PictureType.PNG
                    : PictureData.PictureType.JPEG;
            XSLFPictureData data = slideShow.addPicture(content, type);
            XSLFPictureShape picture = slide.createPicture(data);
            double scale = Math.min(frame.getWidth() / image.getWidth(), frame.getHeight() / image.getHeight());
            double width = image.getWidth() * scale;
            double height = image.getHeight() * scale;
            picture.setAnchor(new Rectangle2D.Double(
                    frame.getX() + (frame.getWidth() - width) / 2,
                    frame.getY() + (frame.getHeight() - height) / 2,
                    width,
                    height
            ));
        } catch (IOException ignored) {
            // битая картинка — слайд останется без неё
        }
    }

    private void notes(XSLFSlide slide, String notes, String attribution) {
        String text = notes == null ? "" : notes.trim();
        if (attribution != null && !attribution.isBlank()) {
            text = (text.isEmpty() ? "" : text + "\n\n") + "Изображение: " + attribution;
        }
        if (text.isEmpty()) {
            return;
        }
        XSLFNotes notesSlide = slideShow.getNotesSlide(slide);
        for (XSLFTextShape shape : notesSlide.getPlaceholders()) {
            if (shape.getTextType() == Placeholder.BODY) {
                shape.setText(text);
                return;
            }
        }
    }

    private static XSLFAutoShape rect(XSLFSlide slide, double x, double y, double width, double height, Color color) {
        XSLFAutoShape shape = slide.createAutoShape();
        shape.setShapeType(ShapeType.RECT);
        shape.setAnchor(new Rectangle2D.Double(x, y, width, height));
        shape.setFillColor(color);
        shape.setLineColor(null);
        return shape;
    }

    private static XSLFTextBox text(XSLFSlide slide, double x, double y, double width, double height,
                                    String value, int fontSize, Color color, boolean bold) {
        XSLFTextBox box = slide.createTextBox();
        box.setAnchor(new Rectangle2D.Double(x, y, width, height));
        box.setWordWrap(true);
        box.clearText();
        run(box.addNewTextParagraph(), value, fontSize, color, bold);
        return box;
    }

    private static void run(XSLFTextParagraph paragraph, String value, int fontSize, Color color, boolean bold) {
        XSLFTextRun run = paragraph.addNewTextRun();
        run.setText(value);
        run.setFontFamily(FONT);
        run.setFontSize((double) fontSize);
        run.setFontColor(color);
        run.setBold(bold);
    }

    /** Чем длиннее заголовок, тем мельче шрифт: PowerPoint не ужимает текст сам при открытии. */
    static int fitSize(String text, int max, int min, int comfortableLength) {
        int length = text == null ? 0 : text.length();
        if (length <= comfortableLength) {
            return max;
        }
        double ratio = (double) comfortableLength / length;
        return Math.max(min, (int) Math.round(max * Math.sqrt(ratio)));
    }

    private static byte[] renderPdf(XMLSlideShow show) throws IOException {
        try (PDDocument document = new PDDocument()) {
            for (XSLFSlide slide : show.getSlides()) {
                BufferedImage image = new BufferedImage((int) WIDTH * 2, (int) HEIGHT * 2, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = image.createGraphics();
                try {
                    graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                    // моноширинный шрифт примеров кода есть не везде, где рисуется PDF
                    graphics.setRenderingHint(org.apache.poi.sl.draw.Drawable.FONT_MAP, java.util.Map.of(CODE_FONT, "Monospaced"));
                    graphics.setPaint(Color.WHITE);
                    graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
                    graphics.scale(2, 2);
                    slide.draw(graphics);
                } finally {
                    graphics.dispose();
                }
                PDPage page = new PDPage(new PDRectangle((float) WIDTH, (float) HEIGHT));
                document.addPage(page);
                PDImageXObject pdfImage = JPEGFactory.createFromImage(document, image, 0.9f);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.drawImage(pdfImage, 0, 0, (float) WIDTH, (float) HEIGHT);
                }
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        }
    }

    private static List<String> strings(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node != null && node.isArray()) {
            node.forEach(item -> {
                String text = item.asText("").trim();
                if (!text.isEmpty()) {
                    values.add(text);
                }
            });
        }
        return values;
    }

    private static String firstOr(JsonNode node, String fallback) {
        List<String> values = strings(node);
        return values.isEmpty() ? fallback : values.get(0);
    }

    private static String textOr(JsonNode node, String fallback) {
        String value = node == null ? "" : node.asText("").trim();
        return value.isEmpty() ? fallback : value;
    }

    public record SlideImage(byte[] content, String attribution) {
    }

    public record Result(byte[] pptx, byte[] pdf, int slideCount) {
    }
}
