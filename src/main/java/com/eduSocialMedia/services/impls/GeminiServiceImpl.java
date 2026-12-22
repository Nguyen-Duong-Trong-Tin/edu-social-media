package com.eduSocialMedia.services.impls;

import java.time.Duration;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.File;
import com.google.genai.types.FileState;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.Part;
import com.google.genai.types.UploadFileConfig;

import com.eduSocialMedia.exceptions.GeminiException;
import com.eduSocialMedia.services.GeminiService;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class GeminiServiceImpl implements GeminiService {
  private static final Duration TIMEOUT = Duration.ofMinutes(5);
  private static final Duration POLL_INTERVAL = Duration.ofSeconds(2);
  private static final int MAX_POLLS = 60;

  private final String model;
  // Null without an API key, which the client refuses to be built without
  private final Client client;

  GeminiServiceImpl(@Value("${gemini.api_key}") String apiKey, @Value("${gemini.model}") String model) {
    this.model = model;
    this.client = apiKey.isBlank() ? null
        : Client.builder()
            .apiKey(apiKey)
            .httpOptions(HttpOptions.builder().timeout((int) TIMEOUT.toMillis()).build())
            .build();
  }

  @PreDestroy
  void close() {
    if (this.client != null) {
      this.client.close();
    }
  }

  @Override
  public boolean isConfigured() {
    return this.client != null;
  }

  @Override
  public String getModel() {
    return this.model;
  }

  @Override
  public String generateText(String prompt) {
    return call(gemini -> textOf(gemini.models.generateContent(this.model, prompt, null)));
  }

  @Override
  public String generateFromAudio(String prompt, byte[] audio, String mimeType) {
    return call(gemini -> {
      File file = gemini.files.upload(audio, UploadFileConfig.builder().mimeType(mimeType).build());
      try {
        File ready = waitUntilActive(gemini, file);
        return textOf(gemini.models.generateContent(this.model,
            Content.fromParts(Part.fromText(prompt), Part.fromUri(ready.uri().orElseThrow(), mimeType)), null));
      } finally {
        delete(gemini, file);
      }
    });
  }

  private static File waitUntilActive(Client gemini, File uploaded) {
    File file = uploaded;
    for (int poll = 0; poll < MAX_POLLS; poll++) {
      FileState.Known state = file.state().map(FileState::knownEnum).orElse(FileState.Known.ACTIVE);
      if (state == FileState.Known.ACTIVE) {
        return file;
      }
      if (state == FileState.Known.FAILED) {
        throw new GeminiException("Gemini could not read the file");
      }
      try {
        Thread.sleep(POLL_INTERVAL);
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        throw new GeminiException("Interrupted while Gemini was reading the file", ex);
      }
      file = gemini.files.get(uploaded.name().orElseThrow(), null);
    }
    throw new GeminiException("Gemini took too long to read the file");
  }

  private static void delete(Client gemini, File file) {
    try {
      gemini.files.delete(file.name().orElseThrow(), null);
    } catch (RuntimeException ex) {
      // Google deletes it by itself after two days
      log.warn("Could not delete a file from Gemini: {}", ex.getMessage());
    }
  }

  private static String textOf(GenerateContentResponse response) {
    String text = response.text();
    if (text == null || text.isBlank()) {
      throw new GeminiException("Gemini gave an empty answer: " + response.finishReason());
    }
    return text.strip();
  }

  private String call(Function<Client, String> request) {
    if (this.client == null) {
      throw new GeminiException("GEMINI_API_KEY is not set");
    }
    try {
      return request.apply(this.client);
    } catch (GeminiException ex) {
      throw ex;
    } catch (RuntimeException ex) {
      // The SDK also throws plain RuntimeExceptions, such as GenAiIOException
      throw new GeminiException("Gemini failed: " + ex.getMessage(), ex);
    }
  }
}
