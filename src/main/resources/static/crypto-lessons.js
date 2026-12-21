/**
 * In-browser walkthrough for challenges 80, 81, and 82.
 * Folds the AsciiDoc code samples and runs the same attack one step at a time.
 * The displayed snippet is what the button runs. Nothing here is eval'd.
 */
(function () {
  var booted = false;

  function el(tag, className, text) {
    var node = document.createElement(tag);
    if (className) {
      node.className = className;
    }
    if (text) {
      node.textContent = text;
    }
    return node;
  }

  function languageOf(block) {
    var code = block.querySelector("code");
    var lang = "";
    if (code && code.dataset && code.dataset.lang) {
      lang = code.dataset.lang;
    } else if (code && code.className) {
      var match = code.className.match(/language-([\w+-]+)/);
      lang = match ? match[1] : "";
    }
    var name = lang.toLowerCase();
    if (name === "python" || name === "py") {
      return "Python";
    }
    if (name === "bash" || name === "sh" || name === "shell") {
      return "Shell";
    }
    if (name === "javascript" || name === "js") {
      return "JavaScript";
    }
    if (!name) {
      return "code";
    }
    return name.charAt(0).toUpperCase() + name.slice(1);
  }

  function foldWithin(root) {
    var seen = {};
    root.querySelectorAll(".listingblock").forEach(function (block) {
      if (block.closest("details.crypto-fold")) {
        return;
      }
      var lang = languageOf(block);
      if (lang === "code") {
        return;
      }
      seen[lang] = (seen[lang] || 0) + 1;
      var details = document.createElement("details");
      details.className = "crypto-fold";
      var summary = document.createElement("summary");
      summary.textContent = "Show " + lang + " " + seen[lang];
      block.parentNode.insertBefore(details, block);
      details.appendChild(summary);
      details.appendChild(block);
    });
  }

  function foldCodeExamples() {
    var description = document.querySelector("[data-cy='challenge-description']");
    var hint = document.querySelector("[data-cy='hint-paragraph']");
    if (description) {
      foldWithin(description);
    }
    if (hint) {
      foldWithin(hint);
    }
  }

  function b64ToBytes(value) {
    var binary = atob(value);
    var out = new Uint8Array(binary.length);
    for (var i = 0; i < binary.length; i++) {
      out[i] = binary.charCodeAt(i);
    }
    return out;
  }

  function bytesToB64(bytes) {
    var binary = "";
    for (var i = 0; i < bytes.length; i++) {
      binary += String.fromCharCode(bytes[i]);
    }
    return btoa(binary);
  }

  function hex(bytes) {
    var parts = [];
    for (var i = 0; i < bytes.length; i++) {
      parts.push(bytes[i].toString(16).padStart(2, "0"));
    }
    return parts.join(" ");
  }

  function xorBytes(left, right) {
    var length = Math.min(left.length, right.length);
    var out = new Uint8Array(length);
    for (var i = 0; i < length; i++) {
      out[i] = left[i] ^ right[i];
    }
    return out;
  }

  function concatBytes(left, right) {
    var out = new Uint8Array(left.length + right.length);
    out.set(left, 0);
    out.set(right, left.length);
    return out;
  }

  function textOf(bytes) {
    return new TextDecoder().decode(bytes);
  }

  function lesson80() {
    var messageA =
      "AAAAAAAAAAAAAAABO6QEsDYxOTM/P3WvXfOWmwrtTj8AOm7qlnge+Ja03VceRDd1rQYIaFjMkyS9";
    var messageB =
      "AAAAAAAAAAAAAAABHakYsHMleDw5P2KvCOvTkxK+DSQcfzD8kGkJ6cNC+oYy0VkVftw+0L2CDGS5";
    var known = "This plaintext is not secret!";
    var decodedA;
    var decodedB;
    var ciphertextA;
    var ciphertextB;
    var mixed;

    return [
      {
        title: "Decode both messages",
        code:
          'const messageA = base64ToBytes("' +
          messageA +
          '");\n' +
          'const messageB = base64ToBytes("' +
          messageB +
          '");\n' +
          "const ivA = messageA.slice(0, 12);\n" +
          "const ivB = messageB.slice(0, 12);",
        run: function () {
          decodedA = b64ToBytes(messageA);
          decodedB = b64ToBytes(messageB);
          return (
            "A is " +
            decodedA.length +
            " bytes. B is " +
            decodedB.length +
            " bytes.\nIV A: " +
            hex(decodedA.slice(0, 12)) +
            "\nIV B: " +
            hex(decodedB.slice(0, 12)) +
            "\nThe IVs match, so both messages were encrypted under the same keystream."
          );
        },
      },
      {
        title: "Drop the 12-byte IV and the 16-byte tag",
        code:
          "const ciphertextA = messageA.slice(12, messageA.length - 16);\n" +
          "const ciphertextB = messageB.slice(12, messageB.length - 16);",
        run: function () {
          ciphertextA = decodedA.slice(12, decodedA.length - 16);
          ciphertextB = decodedB.slice(12, decodedB.length - 16);
          return (
            "Ciphertext A (" +
            ciphertextA.length +
            " bytes): " +
            hex(ciphertextA) +
            "\nCiphertext B (" +
            ciphertextB.length +
            " bytes): " +
            hex(ciphertextB)
          );
        },
      },
      {
        title: "XOR the ciphertexts so the keystream cancels",
        code:
          "// ciphertextA XOR ciphertextB = plaintextA XOR plaintextB\n" +
          "const mixed = xorBytes(ciphertextA, ciphertextB);",
        run: function () {
          mixed = xorBytes(ciphertextA, ciphertextB);
          return (
            "A XOR B: " +
            hex(mixed) +
            "\nThe keystream is gone. What remains is plaintext A XOR plaintext B."
          );
        },
      },
      {
        title: "XOR with the known plaintext",
        code:
          'const known = new TextEncoder().encode("' +
          known +
          '");\n' +
          "const secret = xorBytes(known, mixed);\n" +
          "console.log(new TextDecoder().decode(secret));",
        run: function () {
          var secret = xorBytes(new TextEncoder().encode(known), mixed);
          return "Secret:\n" + textOf(secret) + "\n\nSubmit that text.";
        },
      },
    ];
  }

  function lesson81() {
    var encoded =
      "Dx4tPEtaaXiHlqW0w9Lh8Fy7UDhc6dYhsCutwGoMZna0MgUJ9x9JnvPqpAU7rUnj";
    var blob;

    return [
      {
        title: "Decode the blob and look at IV byte 15",
        code:
          'const blob = base64ToBytes("' +
          encoded +
          '");\n' +
          "console.log(blob[15].toString(16));",
        run: function () {
          blob = b64ToBytes(encoded);
          return (
            "Decoded " +
            blob.length +
            " bytes: IV, one ciphertext block, and a padding block.\nIV byte 15 is 0x" +
            blob[15].toString(16).padStart(2, "0") +
            ".\nThe last plaintext letter sits on that byte."
          );
        },
      },
      {
        title: "Compute the difference between A and E",
        code: 'const delta = "A".charCodeAt(0) ^ "E".charCodeAt(0); // 0x04',
        run: function () {
          var delta = "A".charCodeAt(0) ^ "E".charCodeAt(0);
          return (
            "A is 0x41 and E is 0x45.\nA XOR E is 0x" +
            delta.toString(16).padStart(2, "0") +
            ".\nFlipping the IV by that amount flips the plaintext byte by the same amount."
          );
        },
      },
      {
        title: "Flip IV byte 15",
        code: 'blob[15] ^= "A".charCodeAt(0) ^ "E".charCodeAt(0);',
        run: function () {
          var before = blob[15];
          blob[15] ^= "A".charCodeAt(0) ^ "E".charCodeAt(0);
          return (
            "Byte 15 changed from 0x" +
            before.toString(16).padStart(2, "0") +
            " to 0x" +
            blob[15].toString(16).padStart(2, "0") +
            ".\nThe last letter moves from A to E. The other bytes of the block stay as they are.\nThe padding block is checked against the ciphertext, not the IV, so it stays valid."
          );
        },
      },
      {
        title: "Encode the modified ciphertext",
        code: "console.log(bytesToBase64(blob));",
        run: function () {
          return (
            "Submit this ciphertext, not the new plaintext:\n" + bytesToB64(blob)
          );
        },
      },
    ];
  }

  function askOracle(bytes) {
    var query = new URLSearchParams({ ciphertext: bytesToB64(bytes) });
    return fetch("/challenge/82/oracle?" + query.toString()).then(function (response) {
      if (!response.ok) {
        throw new Error("The oracle returned HTTP " + response.status + ".");
      }
      return response.text().then(function (body) {
        return body.trim() !== "bad padding";
      });
    });
  }

  function lesson82() {
    var encoded =
      "Dx4tPEtaaXiHlqW0w9Lh8EMwErbrq+Ky+4I3a7TPw7aRfrvg9ZwQuLtpB+ZcMpdX";
    var raw = b64ToBytes(encoded);
    var blocks = [];
    for (var offset = 0; offset < raw.length; offset += 16) {
      blocks.push(raw.slice(offset, offset + 16));
    }
    var intermediate = [];
    var plain = [];
    for (var b = 1; b < blocks.length; b++) {
      intermediate.push(new Uint8Array(16));
      plain.push(new Uint8Array(16));
    }
    var queries = 0;
    var steps = [
      {
        title: "Split the blob into 16-byte blocks",
        code:
          'const raw = base64ToBytes("' +
          encoded +
          '");\n' +
          "const blocks = [];\n" +
          "for (let i = 0; i < raw.length; i += 16) {\n" +
          "  blocks.push(raw.slice(i, i + 16));\n" +
          "}\n" +
          "// blocks[0] is the IV. Each later block is changed through the block before it.",
        run: function () {
          return (
            "Decoded " +
            raw.length +
            " bytes into " +
            blocks.length +
            " blocks.\nBlock 0, the IV: " +
            hex(blocks[0]) +
            "\nThe next steps edit the previous block until the oracle accepts the padding, then XOR that guess with the original byte."
          );
        },
      },
    ];

    function recoveredText() {
      var all = new Uint8Array(plain.length * 16);
      for (var i = 0; i < plain.length; i++) {
        all.set(plain[i], i * 16);
      }
      var pad = all[all.length - 1];
      if (pad < 1 || pad > 16 || pad > all.length) {
        return "";
      }
      return textOf(all.slice(0, all.length - pad));
    }

    function printable(byte) {
      return byte >= 32 && byte < 127 ? String.fromCharCode(byte) : ".";
    }

    for (var blockIndex = 1; blockIndex < blocks.length; blockIndex++) {
      for (var index = 15; index >= 0; index--) {
        steps.push(byteStep(blockIndex, index));
      }
    }

    function byteStep(blockIndex, index) {
      var padding = 16 - index;
      return {
        title:
          "Block " +
          blockIndex +
          ", byte " +
          index +
          ": force padding 0x" +
          padding.toString(16),
        code:
          "const index = " +
          index +
          ";\n" +
          "const padding = " +
          padding +
          ";\n" +
          "for (let later = index + 1; later < 16; later++) {\n" +
          "  crafted[later] = intermediate[later] ^ padding;\n" +
          "}\n" +
          "for (let guess = 0; guess < 256; guess++) {\n" +
          "  crafted[index] = guess;\n" +
          "  const accepted = await oracle(concatBytes(crafted, block));\n" +
          "  if (!accepted) continue;\n" +
          "  if (index === 15 && !await oracle(flipPrevious(crafted, block))) continue;\n" +
          "  intermediate[index] = guess ^ padding;\n" +
          "  plain[index] = intermediate[index] ^ previous[index];\n" +
          "  break;\n" +
          "}",
        run: async function (ui) {
          var crafted = new Uint8Array(16);
          var slot = blockIndex - 1;
          for (var later = index + 1; later < 16; later++) {
            crafted[later] = intermediate[slot][later] ^ padding;
          }
          var found = null;
          for (var guess = 0; guess < 256; guess++) {
            if (ui.stopped()) {
              return { stopped: true, text: "Stopped on this byte. Run it again to continue." };
            }
            crafted[index] = guess;
            ui.status(
              "Block " +
                blockIndex +
                " byte " +
                index +
                ": trying 0x" +
                guess.toString(16).padStart(2, "0") +
                " (" +
                queries +
                " queries)"
            );
            var accepted;
            try {
              accepted = await askOracle(concatBytes(crafted, blocks[blockIndex]));
            } catch (error) {
              return { failed: true, text: error.message };
            }
            queries += 1;
            if (!accepted) {
              continue;
            }
            if (index === 15) {
              var check = crafted.slice();
              check[14] ^= 1;
              var stillValid;
              try {
                stillValid = await askOracle(concatBytes(check, blocks[blockIndex]));
              } catch (error) {
                return { failed: true, text: error.message };
              }
              queries += 1;
              if (!stillValid) {
                continue;
              }
            }
            found = guess;
            break;
          }
          if (found === null) {
            return {
              failed: true,
              text: "No guess produced valid padding for block " + blockIndex + " byte " + index + ".",
            };
          }
          intermediate[slot][index] = found ^ padding;
          plain[slot][index] = intermediate[slot][index] ^ blocks[blockIndex - 1][index];
          var byte = plain[slot][index];
          var lines =
            "Oracle accepted guess 0x" +
            found.toString(16).padStart(2, "0") +
            " after " +
            queries +
            " queries.\n" +
            "intermediate[" +
            index +
            "] = guess XOR 0x" +
            padding.toString(16) +
            " = 0x" +
            intermediate[slot][index].toString(16).padStart(2, "0") +
            "\nplaintext[" +
            index +
            "] = intermediate XOR the original previous byte = 0x" +
            byte.toString(16).padStart(2, "0") +
            " '" +
            printable(byte) +
            "'";
          if (blockIndex === blocks.length - 1 && index === 0) {
            lines += "\n\nRecovered plaintext:\n" + recoveredText();
          }
          return { text: lines };
        },
      };
    }

    return steps;
  }

  var INTRO = {
    "challenge-80":
      "Browser version of the nonce-reuse attack. Each snippet is the JavaScript for that step. The key is never used.",
    "challenge-81":
      "Browser version of the CBC bit flip. These steps change IV byte 15 and produce the ciphertext to submit. They do not decrypt the blob.",
    "challenge-82":
      "Browser version of the padding-oracle attack. Each step recovers one plaintext byte by asking /challenge/82/oracle on this server. The full run sends a few thousand requests.",
  };

  function createLesson(id) {
    if (id === "challenge-80") {
      return lesson80();
    }
    if (id === "challenge-81") {
      return lesson81();
    }
    if (id === "challenge-82") {
      return lesson82();
    }
    return [];
  }

  function mountLesson(root) {
    var lessonId = root.dataset.lesson;
    var steps = createLesson(lessonId);
    if (!steps.length) {
      return;
    }
    var cursor = 0;
    var running = false;
    var stop = false;

    var panel = el("section", "crypto-runner");
    panel.setAttribute("data-cy", "crypto-runner");
    panel.appendChild(el("h5", null, "Run this in the browser"));
    panel.appendChild(el("p", null, INTRO[lessonId] || ""));
    var label = el("p", "crypto-step-label");
    var code = el("pre", "crypto-step-code");
    var actions = el("div", "crypto-actions");
    var nextBtn = el("button", "btn btn-primary btn-sm", "Run this step");
    var allBtn = el("button", "btn btn-secondary btn-sm", "Run all steps");
    var stopBtn = el("button", "btn btn-outline-danger btn-sm", "Stop");
    var resetBtn = el("button", "btn btn-outline-secondary btn-sm", "Reset");
    nextBtn.type = "button";
    allBtn.type = "button";
    stopBtn.type = "button";
    resetBtn.type = "button";
    actions.appendChild(nextBtn);
    actions.appendChild(allBtn);
    actions.appendChild(stopBtn);
    actions.appendChild(resetBtn);
    var status = el("p", "crypto-status");
    status.setAttribute("aria-live", "polite");
    var log = el("pre", "crypto-log");
    log.setAttribute("aria-live", "polite");
    panel.appendChild(label);
    panel.appendChild(code);
    panel.appendChild(actions);
    panel.appendChild(status);
    panel.appendChild(log);
    root.appendChild(panel);

    function ui() {
      return {
        stopped: function () {
          return stop;
        },
        status: function (text) {
          status.textContent = text;
        },
      };
    }

    function showCurrent() {
      status.textContent = "";
      if (cursor >= steps.length) {
        label.textContent = "Finished. " + steps.length + " steps ran.";
        code.textContent = "";
        nextBtn.disabled = true;
        allBtn.disabled = true;
        return;
      }
      var step = steps[cursor];
      label.textContent = "Step " + (cursor + 1) + " of " + steps.length + ": " + step.title;
      code.textContent = step.code;
      nextBtn.disabled = false;
      allBtn.disabled = false;
      nextBtn.textContent = cursor === 0 ? "Run this step" : "Run next step";
    }

    function setBusy(busy) {
      running = busy;
      nextBtn.disabled = busy || cursor >= steps.length;
      allBtn.disabled = busy || cursor >= steps.length;
      resetBtn.disabled = busy;
      stopBtn.disabled = !busy;
    }

    async function runOne() {
      if (running || cursor >= steps.length) {
        return false;
      }
      setBusy(true);
      var step = steps[cursor];
      var result;
      try {
        result = await step.run(ui());
      } catch (error) {
        result = { failed: true, text: error.message };
      }
      if (typeof result === "string") {
        result = { text: result };
      }
      if (result.stopped || stop) {
        log.textContent += "Stopped during step " + (cursor + 1) + ".\n" + result.text + "\n\n";
        setBusy(false);
        showCurrent();
        return false;
      }
      log.textContent += "Step " + (cursor + 1) + ": " + step.title + "\n" + result.text + "\n\n";
      log.scrollTop = log.scrollHeight;
      if (result.failed) {
        setBusy(false);
        showCurrent();
        return false;
      }
      cursor += 1;
      setBusy(false);
      showCurrent();
      return true;
    }

    nextBtn.addEventListener("click", function () {
      stop = false;
      runOne();
    });
    allBtn.addEventListener("click", async function () {
      stop = false;
      while (cursor < steps.length && !stop) {
        var advanced = await runOne();
        if (!advanced) {
          break;
        }
      }
    });
    stopBtn.addEventListener("click", function () {
      stop = true;
      status.textContent = "Stopping after the current request...";
    });
    resetBtn.addEventListener("click", function () {
      if (running) {
        return;
      }
      steps = createLesson(lessonId);
      cursor = 0;
      stop = false;
      log.textContent = "";
      showCurrent();
    });

    stopBtn.disabled = true;
    showCurrent();
  }

  function boot() {
    if (booted) {
      return;
    }
    booted = true;
    foldCodeExamples();
    document.querySelectorAll(".crypto-lesson").forEach(mountLesson);
  }

  if (typeof document !== "undefined") {
    if (document.readyState === "loading") {
      document.addEventListener("DOMContentLoaded", boot);
    } else {
      boot();
    }
  }

  if (typeof module !== "undefined" && module.exports) {
    module.exports = {
      createLesson: createLesson,
      b64ToBytes: b64ToBytes,
      bytesToB64: bytesToB64,
    };
  }
})();
