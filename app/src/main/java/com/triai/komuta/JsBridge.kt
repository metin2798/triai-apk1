package com.triai.komuta

import org.json.JSONObject

object JsBridge {

    fun buildInjectPromptJs(provider: AiProvider, text: String, autoSend: Boolean): String {
        val cfg = JSONObject()
            .put("provider", provider.id)
            .put("text", text)
            .put("autoSend", autoSend)
            .toString()

        return """
(function() {
  try {
    var cfg = $cfg;
    var isVisible = function(el) {
      if (!el) return false;
      var rect = el.getBoundingClientRect();
      var style = window.getComputedStyle(el);
      return rect.width > 10 && rect.height > 10 && style.visibility !== 'hidden' && style.display !== 'none';
    };

    var editorSelectors = {
      gemini: [
        'rich-textarea div[contenteditable="true"]',
        'div[contenteditable="true"][role="textbox"]',
        'div.ql-editor[contenteditable="true"]',
        'textarea'
      ],
      claude: [
        'div[contenteditable="true"].ProseMirror',
        'div[contenteditable="true"][role="textbox"]',
        'fieldset div[contenteditable="true"]',
        'textarea'
      ],
      chatgpt: [
        '#prompt-textarea',
        'div[contenteditable="true"]#prompt-textarea',
        'textarea[data-id="root"]',
        'div[contenteditable="true"][role="textbox"]',
        'textarea'
      ]
    };

    var sendSelectors = {
      gemini: [
        'button.send-button',
        'button[aria-label*="Send"]',
        'button[aria-label*="Gönder"]',
        'button[mattooltip*="Send"]',
        'button[mattooltip*="Gönder"]'
      ],
      claude: [
        'button[aria-label*="Send Message"]',
        'button[aria-label*="Send message"]',
        'button[aria-label*="Mesaj gönder"]',
        'button[aria-label*="Send"]',
        'fieldset button[type="button"]:last-of-type'
      ],
      chatgpt: [
        'button[data-testid="send-button"]',
        'button[aria-label*="Send prompt"]',
        'button[aria-label*="Mesaj gönder"]',
        'button[aria-label*="Send"]'
      ]
    };

    var editor = null;
    var eList = editorSelectors[cfg.provider] || ['textarea', 'div[contenteditable="true"]'];
    for (var i = 0; i < eList.length; i++) {
      var foundList = document.querySelectorAll(eList[i]);
      for (var j = 0; j < foundList.length; j++) {
        if (isVisible(foundList[j])) { editor = foundList[j]; break; }
      }
      if (editor) break;
    }

    if (!editor) {
      return JSON.stringify({ ok: false, message: 'Mesaj kutusu bulunamadı (giriş yapılmamış olabilir).' });
    }

    editor.focus();
    if (editor.tagName === 'TEXTAREA' || editor.tagName === 'INPUT') {
      var proto = editor.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      var desc = Object.getOwnPropertyDescriptor(proto, 'value');
      if (desc && desc.set) desc.set.call(editor, cfg.text);
      else editor.value = cfg.text;
      editor.dispatchEvent(new Event('input', { bubbles: true }));
      editor.dispatchEvent(new Event('change', { bubbles: true }));
    } else {
      try {
        var sel = window.getSelection();
        var range = document.createRange();
        range.selectNodeContents(editor);
        sel.removeAllRanges();
        sel.addRange(range);
        document.execCommand('delete', false, null);
      } catch (e) {}
      var inserted = false;
      try { inserted = document.execCommand('insertText', false, cfg.text); } catch (e) {}
      if (!inserted || !(editor.innerText || '').trim()) {
        editor.textContent = cfg.text;
        editor.dispatchEvent(new InputEvent('input', { bubbles: true, data: cfg.text, inputType: 'insertText' }));
      }
    }

    if (!cfg.autoSend) {
      return JSON.stringify({ ok: true, message: 'Kutuya yazıldı.' });
    }

    setTimeout(function() {
      var sList = sendSelectors[cfg.provider] || [];
      var sendBtn = null;
      for (var k = 0; k < sList.length; k++) {
        var btns = document.querySelectorAll(sList[k]);
        for (var m = 0; m < btns.length; m++) {
          var el = btns[m];
          if (isVisible(el) && !el.disabled && el.getAttribute('aria-disabled') !== 'true') {
            sendBtn = el;
            break;
          }
        }
        if (sendBtn) break;
      }
      if (sendBtn) {
        sendBtn.click();
      } else {
        editor.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
      }
    }, 260);

    return JSON.stringify({ ok: true, message: 'Gönderildi.' });
  } catch (err) {
    return JSON.stringify({ ok: false, message: String(err) });
  }
})();
        """.trimIndent()
    }

    fun buildReadLatestResponseJs(provider: AiProvider): String {
        val idJson = JSONObject.quote(provider.id)
        return """
(function() {
  try {
    var provider = $idJson;
    var selectors = {
      gemini: ['model-response message-content', 'message-content .markdown', '.model-response-text'],
      claude: ['[data-is-streaming] .font-claude-message', '.font-claude-message', '[data-testid="assistant-message"]'],
      chatgpt: ['[data-message-author-role="assistant"] .markdown', '[data-message-author-role="assistant"]']
    };
    var list = selectors[provider] || [];
    for (var i = 0; i < list.length; i++) {
      var nodes = document.querySelectorAll(list[i]);
      if (nodes.length > 0) {
        var last = nodes[nodes.length - 1];
        var txt = (last.innerText || last.textContent || '').trim();
        if (txt) return JSON.stringify({ ok: true, text: txt });
      }
    }
    return JSON.stringify({ ok: false, text: '' });
  } catch (e) {
    return JSON.stringify({ ok: false, text: '' });
  }
})();
        """.trimIndent()
    }
}
