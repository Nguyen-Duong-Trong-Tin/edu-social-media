package com.eduSocialMedia.utils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MarkdownUtilTest {
  @Test
  void rendersNotesWithoutAnythingThatCouldHarmTheReader() {
    String html = MarkdownUtil.toMailHtml("""
        ## Việc cần làm
        - [ ] Chấm bài – **Cô Ánh**
        - [x] Gửi đề

        <script>alert(1)</script>

        [bấm vào **đây**](https://evil.test) ![ảnh](https://evil.test/a.png)
        """);

    assertThat(html).contains("<h2>Việc cần làm</h2>", "<li>☐ Chấm bài – <strong>Cô Ánh</strong></li>",
        "<li>☑ Gửi đề</li>", "&lt;script&gt;", "bấm vào <strong>đây</strong> ảnh");
    assertThat(html).doesNotContain("<script", "<a ", "<img", "evil.test");
  }
}
