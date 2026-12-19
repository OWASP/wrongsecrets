package org.owasp.wrongsecrets.challenges.docker;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Padding oracle for challenge 82. The body is {@code ok} or {@code bad padding}. */
@RestController
public class Challenge82Controller {

  @GetMapping(value = "/challenge/82/oracle", produces = MediaType.TEXT_PLAIN_VALUE)
  public ResponseEntity<String> oracle(
      @RequestParam(value = "ciphertext", required = false) String ciphertext) {
    return ResponseEntity.ok()
        .contentType(MediaType.TEXT_PLAIN)
        .body(Challenge82.judge(ciphertext));
  }
}
