import {basicSetup, EditorView} from 'codemirror';
import {css} from '@codemirror/lang-css';

function createEditor(form, onChange) {
  const textarea = form.querySelector('textarea');
  const editor = new EditorView({
    doc: textarea.value,
    parent: textarea.parentNode,
    extensions: [
      basicSetup,
      css(),
      EditorView.contentAttributes.of({
        'aria-labelledby': 'homepage-css-label',
        'aria-describedby': 'homepage-css-help'
      }),
      EditorView.updateListener.of(update => {
        if (update.docChanged) {
          onChange(update.state.doc.toString());
        }
      })
    ]
  });
  textarea.hidden = true;
  form.querySelector('#homepage-css-label').addEventListener('click', () => editor.focus());
  return editor;
}

function initLibraryEditor(form) {
  const textarea = form.querySelector('textarea');
  const status = form.querySelector('[data-css-status]');
  createEditor(form, cssText => { textarea.value = cssText; });
  form.addEventListener('submit', event => {
    if (!textarea.value.trim() || textarea.value.length > textarea.maxLength) {
      event.preventDefault();
      status.textContent = textarea.value.trim()
        ? 'La feuille CSS dépasse la taille maximale autorisée.'
        : 'Saisissez une feuille de style CSS.';
    }
  });
}

function initSpaceEditor(panel) {
  const form = panel.querySelector('form');
  const textarea = form.querySelector('textarea');
  const saveButton = form.querySelector('[type="submit"]');
  const resetButton = form.querySelector('[data-reset-css]');
  const status = form.querySelector('[data-css-status]');
  const preview = panel.querySelector('iframe');
  const width = panel.querySelector('[data-preview-width]');
  let savedCss = textarea.value;
  let previewStyle;
  let previewTimer;

  const editor = createEditor(form, () => {
    clearTimeout(previewTimer);
    previewTimer = setTimeout(refreshPreview, 160);
    refreshButtons();
  });

  function replaceCss(cssText) {
    editor.dispatch({changes: {from: 0, to: editor.state.doc.length, insert: cssText}});
  }

  function refreshPreview() {
    if (previewStyle) {
      previewStyle.textContent = editor.state.doc.toString();
    }
  }

  function activatePreview() {
    previewStyle = undefined;
    const page = preview.contentDocument;
    const savedStyle = page?.querySelector('[data-homepage-appearance]');
    if (!savedStyle) {
      return;
    }
    previewStyle = page.createElement('style');
    savedStyle.replaceWith(previewStyle);
    page.addEventListener('click', event => {
      if (event.target.closest('a')) {
        event.preventDefault();
      }
    }, true);
    page.addEventListener('submit', event => event.preventDefault(), true);
    refreshPreview();
  }

  preview.addEventListener('load', activatePreview);
  activatePreview();
  width.addEventListener('change', () => {
    preview.style.width = width.value === 'full' ? '' : width.value + 'px';
  });

  let saving = false;
  function refreshButtons() {
    const draft = editor.state.doc.toString();
    saveButton.disabled = saving || draft === savedCss;
    resetButton.disabled = saving || !draft;
  }

  resetButton.addEventListener('click', () => {
    replaceCss('');
    status.textContent = 'L’aperçu utilise l’apparence par défaut. Cliquez sur « Appliquer à la page » pour l’enregistrer.';
  });
  refreshButtons();

  form.addEventListener('submit', async event => {
    event.preventDefault();
    const draft = editor.state.doc.toString();
    if (draft.length > Number(form.dataset.cssLimit)) {
      status.textContent = 'La feuille CSS dépasse la taille maximale autorisée.';
      return;
    }
    saving = true;
    refreshButtons();
    status.textContent = 'Enregistrement…';
    try {
      const body = new URLSearchParams({css: draft, revision: form.dataset.revision});
      // Silverpeas adds its session CSRF token to context-relative XMLHttpRequests.
      const response = await new Promise((resolve, reject) => {
        const xhr = new XMLHttpRequest();
        xhr.open('POST', form.getAttribute('action'));
        xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded;charset=UTF-8');
        xhr.setRequestHeader('X-Aurora-CSRF', form.dataset.csrf);
        xhr.timeout = 60000;
        xhr.onload = () => resolve(xhr);
        xhr.onerror = xhr.ontimeout = reject;
        xhr.send(body.toString());
      });
      if (response.status === 409) {
        status.textContent = 'L’apparence a été modifiée depuis l’ouverture de l’éditeur. Copiez vos changements puis rechargez la page.';
      } else if (response.status !== 200 ||
          !response.getResponseHeader('Content-Type')?.startsWith('text/plain')) {
        status.textContent = 'Impossible d’appliquer l’apparence. Vérifiez votre session et réessayez.';
      } else {
        form.dataset.revision = response.responseText;
        savedCss = draft.trim() ? draft : '';
        status.textContent = 'Apparence appliquée à la page d’accueil.';
      }
    } catch {
      status.textContent = 'Impossible de joindre le serveur.';
    } finally {
      saving = false;
      refreshButtons();
    }
  });
  const library = form.querySelector('[data-library-css-url]');
  if (library) {
    const choice = library.querySelector('select');
    const load = library.querySelector('button');
    choice.addEventListener('change', () => { load.disabled = !choice.value; });
    load.addEventListener('click', async () => {
      const current = editor.state.doc.toString();
      if (current !== savedCss && !window.confirm('Remplacer le brouillon CSS par cette apparence ?')) {
        return;
      }
      const url = new URL(library.dataset.libraryCssUrl, window.location.href);
      url.searchParams.set('item', choice.value);
      load.disabled = true;
      choice.disabled = true;
      try {
        const response = await fetch(url);
        if (!response.ok) {
          throw new Error('Appearance unavailable');
        }
        const imported = await response.text();
        if (editor.state.doc.toString() === current) {
          replaceCss(imported);
          status.textContent = 'Apparence chargée dans l’aperçu. Cliquez sur « Appliquer à la page » pour l’enregistrer dans cet espace.';
        } else {
          status.textContent = 'Le brouillon a changé pendant le chargement. Vos modifications sont conservées.';
        }
      } catch {
        status.textContent = 'Impossible de charger cette apparence.';
      } finally {
        choice.disabled = false;
        load.disabled = !choice.value;
      }
    });
  }
}

const libraryEditor = document.querySelector('[data-appearance-library-editor]');
const spaceEditor = document.querySelector('.homepage-appearance');
if (libraryEditor) {
  initLibraryEditor(libraryEditor);
}
if (spaceEditor) {
  initSpaceEditor(spaceEditor);
}
