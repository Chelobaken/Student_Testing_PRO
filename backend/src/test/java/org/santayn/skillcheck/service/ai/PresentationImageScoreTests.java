package org.santayn.skillcheck.service.ai;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Пороги подбора картинок — на оценках CLIP, записанных при сборке демо-презентаций. */
class PresentationImageScoreTests {

    @Test
    void junkWithoutTitleMatchIsRejectedEvenWithAHigherClipScore() {
        assertThat(PresentationBuildService.imageScore(0.246, 0)).as("Rakonto 01 на «phishing link address»").isNegative();
        assertThat(PresentationBuildService.imageScore(0.241, 0)).as("«125» на «phishing click»").isNegative();
        assertThat(PresentationBuildService.imageScore(0.235, 0)).as("дверь «101» на «urgent email pressure»").isNegative();
    }

    @Test
    void halfTitleMatchNeedsAConfidentScore() {
        assertThat(PresentationBuildService.imageScore(0.233, 0.5)).as("Center Channel на «phishing channels»").isNegative();
        assertThat(PresentationBuildService.imageScore(0.213, 0.5)).as("Sender Bad Marienberg на «email sender»").isNegative();
        assertThat(PresentationBuildService.imageScore(0.244, 0.5)).as("Phishing mail на «phishing link»").isPositive();
    }

    @Test
    void fullTitleMatchIsEnoughWithAModestScore() {
        assertThat(PresentationBuildService.imageScore(0.201, 1.0)).as("Keepass Password Manager").isPositive();
        assertThat(PresentationBuildService.imageScore(0.223, 1.0)).as("twitter-phishing-email").isPositive();
    }

    @Test
    void shortenedQueryNeedsAFullTitleMatchAndAReasonableScore() {
        assertThat(PresentationBuildService.imageScore(0.199, 1.0, 2, true)).as("аптечка на «first response»").isNegative();
        assertThat(PresentationBuildService.imageScore(0.223, 1.0, 2, true)).as("twitter-phishing-email").isPositive();
        assertThat(PresentationBuildService.imageScore(0.30, 0.5, 2, true)).isNegative();
    }

    @Test
    void clearlyMatchingPictureWithoutTitleStillPasses() {
        assertThat(PresentationBuildService.imageScore(0.29, 0)).isPositive();
    }
}
