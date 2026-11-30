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
        ? window.auroraHomepageMessage("appearance.la-feuille-css-depasse-la-taille-maximale")
        : window.auroraHomepageMessage("appearance.saisissez-une-feuille-de-style-css");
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
      status.textContent = window.auroraHomepageMessage("appearance.autorisez-louverture-dun-nouvel-onglet-pour-afficher");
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
    status.textContent = window.auroraHomepageMessage("appearance.defaultPreview");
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
      status.textContent = window.auroraHomepageMessage("appearance.la-feuille-css-depasse-la-taille-maximale");
      return;
    }
    saving = true;
    refreshButtons();
    status.textContent = window.auroraHomepageMessage("appearance.enregistrement");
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
        status.textContent = window.auroraHomepageMessage("appearance.ce-nom-est-deja-utilise-choisissez-un");
      } else if (response.status === 409) {
        status.textContent = window.auroraHomepageMessage("appearance.changedElsewhere");
      } else if (response.status !== 200 ||
          !response.getResponseHeader('Content-Type')?.startsWith('text/plain')) {
        status.textContent = saveToLibrary
          ? window.auroraHomepageMessage("appearance.impossible-denregistrer-lapparence-dans-la-bibliotheque")
          : window.auroraHomepageMessage("appearance.impossible-dappliquer-lapparence-verifiez-votre-session-et");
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
          ? window.auroraHomepageMessage("appearance.apparence-creee-dans-la-bibliotheque")
          : window.auroraHomepageMessage("appearance.modifications-enregistrees-dans-la-bibliotheque");
      } else {
        form.dataset.revision = response.responseText;
        savedCss = draft.trim() ? draft : '';
        status.textContent = window.auroraHomepageMessage("appearance.apparence-appliquee-a-la-page-daccueil");
      }
    } catch {
      status.textContent = window.auroraHomepageMessage("appearance.impossible-de-joindre-le-serveur");
    } finally {
      saving = false;
      refreshButtons();
    }
  });
  choice.addEventListener('change', refreshButtons);
  load.addEventListener('click', async () => {
    const current = editor.state.doc.toString();
    if (current !== (loadedAppearance?.css ?? savedCss) && current !== savedCss && !window.confirm(window.auroraHomepageMessage("appearance.remplacer-le-brouillon-css-par-cette-apparence"))) {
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
        throw new Error(window.auroraHomepageMessage("appearance.appearance-unavailable"));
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
        status.textContent = window.auroraHomepageMessage("appearance.apparence-chargee-dans-lapercu-cliquez-sur-appliquer");
      } else {
        status.textContent = window.auroraHomepageMessage("appearance.le-brouillon-a-change-pendant-le-chargement");
      }
    } catch {
      status.textContent = window.auroraHomepageMessage("appearance.impossible-de-charger-cette-apparence");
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
