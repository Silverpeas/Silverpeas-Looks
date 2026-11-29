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
      EditorView.lineWrapping,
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
  const librarySave = form.querySelector('[data-save-library]');
  const libraryUpdate = form.querySelector('[data-update-library]');
  const libraryEdit = form.querySelector('[data-library-edit]');
  const libraryEditName = form.querySelector('[data-library-edit-name]');
  const libraryName = form.querySelector('#homepage-appearance-name');
  const library = form.querySelector('[data-library-css-url]');
  const choice = library.querySelector('select');
  const load = library.querySelector('button');
  const resetButton = form.querySelector('[data-reset-css]');
  const status = form.querySelector('[data-css-status]');
  const preview = panel.querySelector('iframe');
  const openPreview = panel.querySelector('[data-open-preview]');
  const previewUrl = new URL(preview.src);
  const previewStyles = new WeakMap();
  let previewTab;
  let tabTimer;
  let savedCss = textarea.value;
  let previewTimer;
  let loadedAppearance;
  let saving = false;
  let loading = false;

  const editor = createEditor(form, () => {
    clearTimeout(previewTimer);
    previewTimer = setTimeout(refreshPreview, 160);
    refreshButtons();
  });

  function replaceCss(cssText) {
    editor.dispatch({changes: {from: 0, to: editor.state.doc.length, insert: cssText}});
  }

  function updatePreview(target) {
    let page;
    try {
      page = target?.document;
      if (page?.URL !== previewUrl.href) {
        return;
      }
    } catch {
      // The tab can be used to navigate outside the Silverpeas origin.
      return;
    }
    let style = previewStyles.get(page);
    if (!style) {
      const savedStyle = page.querySelector('[data-homepage-appearance]');
      if (!savedStyle) {
        return;
      }
      style = page.createElement('style');
      savedStyle.replaceWith(style);
      previewStyles.set(page, style);
    }
    const draft = editor.state.doc.toString();
    if (style.textContent !== draft) {
      style.textContent = draft;
    }
  }

  function refreshPreview() {
    updatePreview(preview.contentWindow);
    updatePreview(previewTab);
  }

  preview.addEventListener('load', () => {
    updatePreview(preview.contentWindow);
    const page = preview.contentDocument;
    page?.addEventListener('click', event => {
      if (event.target.closest('a')) {
        event.preventDefault();
      }
    }, true);
    page?.addEventListener('submit', event => event.preventDefault(), true);
  });
  refreshPreview();

  openPreview.addEventListener('click', () => {
    if (previewTab && !previewTab.closed) {
      previewTab.focus();
      return;
    }
    previewTab = window.open(previewUrl.href, '_blank');
    if (!previewTab) {
      status.textContent = 'Autorisez l’ouverture d’un nouvel onglet pour afficher l’aperçu.';
      return;
    }
    previewTab.opener = null;
    clearInterval(tabTimer);
    tabTimer = setInterval(() => {
      if (previewTab.closed) {
        clearInterval(tabTimer);
        previewTab = null;
        return;
      }
      updatePreview(previewTab);
    }, 300);
  });

  function refreshButtons() {
    const draft = editor.state.doc.toString();
    const busy = saving || loading;
    const editingChoice = loadedAppearance?.id === choice.value && !!loadedAppearance.revision;
    choice.disabled = busy;
    load.disabled = busy || !choice.value;
    saveButton.disabled = busy || draft === savedCss;
    librarySave.disabled = busy || !draft.trim() || !libraryName.value.trim();
    libraryEdit.hidden = !editingChoice;
    libraryUpdate.disabled = busy || !editingChoice || !draft.trim() || draft === loadedAppearance.css;
    libraryEditName.textContent = editingChoice ? loadedAppearance.name : '';
    resetButton.disabled = saving || !draft;
  }

  libraryName.addEventListener('input', refreshButtons);
  libraryName.addEventListener('keydown', event => {
    if (event.key === 'Enter' && !event.isComposing) {
      event.preventDefault();
      if (!librarySave.disabled) {
        form.requestSubmit(librarySave);
      }
    }
  });
  resetButton.addEventListener('click', () => {
    replaceCss('');
    status.textContent = 'L’aperçu utilise l’apparence par défaut. Cliquez sur « Appliquer à la page » pour l’enregistrer.';
  });
  refreshButtons();

  form.addEventListener('submit', async event => {
    event.preventDefault();
    const createAppearance = event.submitter === librarySave;
    const updateAppearance = event.submitter === libraryUpdate;
    const saveToLibrary = createAppearance || updateAppearance;
    const name = libraryName.value.trim();
    const draft = editor.state.doc.toString();
    if (saving || loading || (createAppearance && librarySave.disabled) ||
        (updateAppearance && libraryUpdate.disabled)) {
      return;
    }
    if (draft.length > Number(form.dataset.cssLimit)) {
      status.textContent = 'La feuille CSS dépasse la taille maximale autorisée.';
      return;
    }
    saving = true;
    refreshButtons();
    status.textContent = 'Enregistrement…';
    try {
      const body = new URLSearchParams({css: draft});
      if (createAppearance) {
        body.set('libraryName', name);
      } else if (updateAppearance) {
        body.set('libraryItem', loadedAppearance.id);
        body.set('libraryRevision', loadedAppearance.revision);
      } else {
        body.set('revision', form.dataset.revision);
      }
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
      if (response.status === 409 &&
          response.getResponseHeader('X-Aurora-Appearance-Error') === 'duplicate-name') {
        status.textContent = 'Ce nom est déjà utilisé. Choisissez un autre nom ou chargez l’apparence existante pour la modifier.';
      } else if (response.status === 409) {
        status.textContent = 'L’apparence a été modifiée depuis l’ouverture de l’éditeur. Copiez vos changements puis rechargez la page.';
      } else if (response.status !== 200 ||
          !response.getResponseHeader('Content-Type')?.startsWith('text/plain')) {
        status.textContent = saveToLibrary
          ? 'Impossible d’enregistrer l’apparence dans la bibliothèque.'
          : 'Impossible d’appliquer l’apparence. Vérifiez votre session et réessayez.';
      } else if (saveToLibrary) {
        const id = response.responseText;
        if (createAppearance) {
          choice.add(new Option(name, id));
          if (libraryName.value.trim() === name) {
            libraryName.value = '';
          }
        }
        choice.value = id;
        loadedAppearance = {
          id,
          name: choice.selectedOptions[0].text,
          revision: response.getResponseHeader('X-Aurora-Appearance-Revision'),
          css: draft
        };
        status.textContent = createAppearance
          ? 'Apparence créée dans la bibliothèque.'
          : 'Modifications enregistrées dans la bibliothèque.';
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
  choice.addEventListener('change', refreshButtons);
  load.addEventListener('click', async () => {
    const current = editor.state.doc.toString();
    if (current !== (loadedAppearance?.css ?? savedCss) && current !== savedCss && !window.confirm('Remplacer le brouillon CSS par cette apparence ?')) {
      return;
    }
    const url = new URL(library.dataset.libraryCssUrl, window.location.href);
    const id = choice.value;
    const name = choice.selectedOptions[0].text;
    url.searchParams.set('item', id);
    loading = true;
    refreshButtons();
    try {
      const response = await fetch(url);
      if (!response.ok) {
        throw new Error('Appearance unavailable');
      }
      const imported = await response.text();
      if (editor.state.doc.toString() === current) {
        loadedAppearance = {
          id,
          name,
          revision: response.headers.get('X-Aurora-Appearance-Revision'),
          css: imported
        };
        replaceCss(imported);
        status.textContent = 'Apparence chargée dans l’aperçu. Cliquez sur « Appliquer à la page » pour l’enregistrer dans cet espace.';
      } else {
        status.textContent = 'Le brouillon a changé pendant le chargement. Vos modifications sont conservées.';
      }
    } catch {
      status.textContent = 'Impossible de charger cette apparence.';
    } finally {
      loading = false;
      refreshButtons();
    }
  });
}

const libraryEditor = document.querySelector('[data-appearance-library-editor]');
const spaceEditor = document.querySelector('.homepage-appearance');
if (libraryEditor) {
  initLibraryEditor(libraryEditor);
}
if (spaceEditor) {
  initSpaceEditor(spaceEditor);
}
