package org.santayn.skillcheck.service.ai;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RemoteImageFetcherTests {

    @Test
    void jpegAndPngAreKeptAsIs() throws Exception {
        RemoteImageFetcher.Image jpeg = new RemoteImageFetcher.Image(new byte[] {1, 2, 3}, "image/jpeg");

        assertThat(RemoteImageFetcher.toSlideFormat(jpeg)).isSameAs(jpeg);
    }

    @Test
    void otherFormatsAreReencodedForTheSlide() throws Exception {
        ByteArrayOutputStream gif = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB), "gif", gif);

        RemoteImageFetcher.Image converted = RemoteImageFetcher.toSlideFormat(
                new RemoteImageFetcher.Image(gif.toByteArray(), "image/gif"));

        assertThat(converted.contentType()).isIn("image/jpeg", "image/png");
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(converted.content()));
        assertThat(decoded.getWidth()).isEqualTo(40);
        assertThat(decoded.getHeight()).isEqualTo(20);
    }

    @Test
    void webpReaderIsAvailable() {
        assertThat(ImageIO.getImageReadersByMIMEType("image/webp").hasNext())
                .as("плагин WebP (TwelveMonkeys) подключён")
                .isTrue();
    }

    @Test
    void unreadableImageIsReportedInsteadOfSilentlyDropped() {
        assertThatThrownBy(() -> RemoteImageFetcher.toSlideFormat(
                new RemoteImageFetcher.Image(new byte[] {0, 1, 2}, "image/webp")))
                .isInstanceOf(AiUnavailableException.class);
    }
}
