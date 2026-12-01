import {basicSetup, EditorView} from 'codemirror';
import {Compartment, EditorState} from '@codemirror/state';
import {css} from '@codemirror/lang-css';

function createEditor(form, onChange, extensions = []) {
  const textarea = form.querySelector('textarea');
  const editor = new EditorView({
    doc: textarea.value,
    parent: textarea.parentNode,
    extensions: [
      basicSetup,
      css(),
      ...extensions,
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
  return editor;
}

function initLibraryEditor(form) {
  const textarea = form.querySelector('textarea');
  const status = form.querySelector('[data-css-status]');
  const editor = createEditor(form, cssText => { textarea.value = cssText; });
  form.querySelector('#homepage-css-label').addEventListener('click', () => editor.focus());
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
  const saveButton = form.querySelector('[data-apply-appearance]');
  const librarySave = form.querySelector('[data-save-library]');
  const libraryUpdate = form.querySelector('[data-update-library]');
  const editButton = form.querySelector('[data-edit-appearance]');
  const copyButton = form.querySelector('[data-copy-appearance]');
  const selectionMode = form.querySelector('[data-appearance-select]');
  const copyMode = form.querySelector('[data-appearance-copy]');
  const editMode = form.querySelector('[data-appearance-edit]');
  const cancelButtons = form.querySelectorAll('[data-cancel-mode]');
  const propagation = form.querySelector('[data-propagate-appearance]');
  const localEditName = form.querySelector('[data-local-edit-name]');
  const localSave = form.querySelector('[data-save-page-css]');
  const propagationOption = propagation.closest('label');
  const libraryEditName = form.querySelector('[data-library-edit-name]');
  const libraryName = form.querySelector('#homepage-appearance-name');
  const currentAppearance = form.querySelector('[data-current-appearance]');
  const choice = selectionMode.querySelector('select');
  const status = form.querySelector('[data-css-status]');
  const preview = panel.querySelector('iframe');
  const openPreview = panel.querySelector('[data-open-preview]');
  const previewUrl = new URL(preview.src);
  const previewStyles = new WeakMap();
  let previewTab;
  let tabTimer;
  let savedCss = textarea.value;
  let appliedAppearanceId;
  let previewTimer;
  let loadedAppearance;
  let editor;
  let saving = false;
  let loading = false;
  const editability = new Compartment();

  form.querySelector('#homepage-css-label').addEventListener('click', () => editor?.focus());

  function draftCss() {
    return editor?.state.doc.toString() ?? loadedAppearance?.css ?? savedCss;
  }

  function showMode(mode) {
    selectionMode.hidden = mode !== selectionMode;
    copyMode.hidden = mode !== copyMode;
    editMode.hidden = mode !== editMode;
    refreshButtons();
  }

  function startEditing() {
    textarea.value = draftCss();
    localEditName.hidden = !!loadedAppearance;
    libraryEditName.hidden = !loadedAppearance;
    libraryEditName.textContent = loadedAppearance?.name ?? '';
    propagationOption.hidden = !loadedAppearance;
    localSave.hidden = !!loadedAppearance;
    libraryUpdate.hidden = !loadedAppearance;
    propagation.checked = false;
    showMode(editMode);
    editor = createEditor(form, () => {
      clearTimeout(previewTimer);
      previewTimer = setTimeout(refreshPreview, 160);
      refreshButtons();
    }, [editability.of([])]);
    editor.focus();
  }

  function returnToSelection() {
    if (editor) {
      editor.destroy();
      editor = undefined;
    }
    showMode(selectionMode);
    refreshPreview();
    choice.focus();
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
    const draft = draftCss();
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
    const draft = draftCss();
    const busy = saving || loading;
    const isApplied = !loadedAppearance ||
        (draft === savedCss && appliedAppearanceId === loadedAppearance.id);
    const editable = !loadedAppearance || !!loadedAppearance.revision;
    choice.disabled = busy;
    currentAppearance.hidden = busy || !isApplied;
    saveButton.disabled = busy || isApplied;
    editButton.hidden = !editable;
    editButton.disabled = busy;
    copyButton.hidden = !!loadedAppearance?.revision || !draft.trim();
    copyButton.disabled = busy;
    libraryName.disabled = busy;
    propagation.disabled = busy;
    cancelButtons.forEach(button => { button.disabled = busy; });
    librarySave.disabled = busy || copyMode.hidden || !libraryName.value.trim();
    libraryUpdate.disabled = busy || editMode.hidden || libraryUpdate.hidden ||
        !draft.trim() || draft === loadedAppearance?.css;
    localSave.disabled = busy || editMode.hidden || localSave.hidden || draft === savedCss;
  }

  editButton.addEventListener('click', () => {
    status.textContent = '';
    startEditing();
  });
  copyButton.addEventListener('click', () => {
    status.textContent = '';
    libraryName.value = '';
    showMode(copyMode);
    libraryName.focus();
  });
  cancelButtons.forEach(button => button.addEventListener('click', () => {
    if (editor && draftCss() !== (loadedAppearance?.css ?? savedCss) &&
        !window.confirm(window.auroraHomepageMessage("appearance.discardCssDraft"))) {
      return;
    }
    status.textContent = '';
    returnToSelection();
  }));
  libraryName.addEventListener('input', refreshButtons);
  libraryName.addEventListener('keydown', event => {
    if (event.key === 'Enter' && !event.isComposing) {
      event.preventDefault();
      if (!librarySave.disabled) {
        form.requestSubmit(librarySave);
      }
    }
  });
  refreshButtons();

  form.addEventListener('submit', async event => {
    event.preventDefault();
    const createAppearance = event.submitter === librarySave;
    const updateAppearance = event.submitter === libraryUpdate;
    const saveToLibrary = createAppearance || updateAppearance;
    const savePageCss = event.submitter === localSave;
    const name = libraryName.value.trim();
    const draft = draftCss();
    if (!event.submitter || event.submitter.disabled ||
        (!saveToLibrary && !savePageCss && selectionMode.hidden)) {
      return;
    }
    if (draft.length > Number(form.dataset.cssLimit)) {
      status.textContent = window.auroraHomepageMessage("appearance.la-feuille-css-depasse-la-taille-maximale");
      return;
    }
    saving = true;
    editor?.dispatch({effects: editability.reconfigure([
      EditorState.readOnly.of(true),
      EditorView.editable.of(false)
    ])});
    refreshButtons();
    status.textContent = window.auroraHomepageMessage("appearance.enregistrement");
    try {
      const body = new URLSearchParams({css: draft});
      if (createAppearance) {
        body.set('libraryName', name);
      } else if (updateAppearance) {
        body.set('libraryItem', loadedAppearance.id);
        body.set('libraryRevision', loadedAppearance.revision);
        if (propagation.checked) {
          body.set('propagateAppearance', 'true');
          body.set('revision', form.dataset.revision);
        }
      } else {
        body.set('revision', form.dataset.revision);
        if (loadedAppearance?.revision && draft === loadedAppearance.css) {
          body.set('sourceAppearance', loadedAppearance.id);
        }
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
        const pageRevision = response.getResponseHeader('X-Aurora-Page-Appearance-Revision');
        if (pageRevision) {
          form.dataset.revision = pageRevision;
          savedCss = draft;
          appliedAppearanceId = id;
        }
        if (createAppearance) {
          choice.add(new Option(name, id));
        }
        choice.value = id;
        loadedAppearance = {
          id,
          name: choice.selectedOptions[0].text,
          revision: response.getResponseHeader('X-Aurora-Appearance-Revision'),
          css: draft
        };
        saving = false;
        if (createAppearance) {
          startEditing();
        } else {
          returnToSelection();
        }
        status.textContent = createAppearance
          ? window.auroraHomepageMessage("appearance.apparence-creee-dans-la-bibliotheque")
          : window.auroraHomepageMessage("appearance.modifications-enregistrees-dans-la-bibliotheque");
      } else {
        form.dataset.revision = response.responseText;
        savedCss = draft.trim() ? draft : '';
        appliedAppearanceId = loadedAppearance?.id;
        if (savePageCss) {
          returnToSelection();
        }
        status.textContent = window.auroraHomepageMessage("appearance.apparence-appliquee-a-la-page-daccueil");
      }
    } catch {
      status.textContent = window.auroraHomepageMessage("appearance.impossible-de-joindre-le-serveur");
    } finally {
      saving = false;
      editor?.dispatch({effects: editability.reconfigure([])});
      refreshButtons();
    }
  });
  choice.addEventListener('change', async () => {
    const id = choice.value;
    status.textContent = '';
    if (!id) {
      loadedAppearance = undefined;
      refreshButtons();
      refreshPreview();
      return;
    }
    const url = new URL(selectionMode.dataset.libraryCssUrl, window.location.href);
    const name = choice.selectedOptions[0].text;
    url.searchParams.set('item', id);
    loading = true;
    refreshButtons();
    try {
      const response = await fetch(url);
      if (!response.ok) {
        throw new Error('Appearance unavailable');
      }
      loadedAppearance = {
        id,
        name,
        revision: response.headers.get('X-Aurora-Appearance-Revision'),
        css: await response.text()
      };
      refreshPreview();
      if (!loadedAppearance.revision) {
        status.textContent = window.auroraHomepageMessage("appearance.builtInReadOnly");
      }
    } catch {
      choice.value = loadedAppearance?.id ?? '';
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
