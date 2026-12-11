document.addEventListener('DOMContentLoaded', () => {
  const page = document.querySelector('.personal-dashboard');
  if (!page) return;
  const columns = [...page.querySelector('.personal-widget-columns').children];
  const settings = page.querySelector('.personal-settings');
  const limit = settings.querySelector('[name=limit]');
  const feed = settings.querySelector('[name=feed]');
  const appType = settings.querySelector("[name=appType]");
  let dragged, marker;

  function save() {
    const target = page.querySelector('.personal-save');
    columns.forEach((zone, i) => {
      for (const card of zone.children) {
        const input = document.createElement('input');
        input.type = 'hidden';
        input.name = i ? 'right' : 'left';
        input.value = card.dataset.id;
        target.append(input);
        if (card.dataset.appType) {
          const field = input.cloneNode();
          field.name = 'appType.' + card.dataset.id;
          field.value = card.dataset.appType;
          target.append(field);
        }
        if (card.dataset.feed) {
          const field = input.cloneNode();
          field.name = 'feed.' + card.dataset.id;
          field.value = card.dataset.feed;
          target.append(field);
        }
        if (card.dataset.limit) {
          const field = input.cloneNode();
          field.name = 'limit.' + card.dataset.id;
          field.value = card.dataset.limit;
          target.append(field);
        }
      }
    });
    target.submit();
  }

  function saveWidget(tile, card, value) {
    const item = card || document.createElement('article');
    if (!card) {
      let id = tile.dataset.id;
      if (id === 'personal-rss' || id === 'recent-apps') {
        let n = 1;
        while (page.querySelector(`.personal-card[data-id="${id}-${n}"]`)) n++;
        id += '-' + n;
      }
      item.dataset.id = id;
    }
    if (tile.dataset.type === 'personal-rss') item.dataset.feed = feed.value;
    if (tile.dataset.type === "recent-apps") item.dataset.appType = appType.value;
    item.dataset.limit = value;
    if (!card) columns[0].append(item);
    save();
  }

  function open(tile, card) {
    const label = tile.dataset.limitLabel;
    if (!label) {
      saveWidget(tile, card, '');
      return;
    }
    settings.querySelector('.personal-settings-name').textContent =
        tile.querySelector('.homepage-catalog-name').textContent;
    settings.querySelector('.personal-limit-label').textContent = label;
    appType.closest("[data-app-type-field]").hidden = tile.dataset.type !== "recent-apps";
    appType.value = card?.dataset.appType || "";
    feed.closest("[data-feed-field]").hidden = tile.dataset.type !== "personal-rss";
    feed.value = card?.dataset.feed || "";
    limit.value = card?.dataset.limit || '';
    jQuery(settings).popup('validation', {
      title: card ? page.dataset.editWidget : page.dataset.addWidget,
      callback: () => {
        if (tile.dataset.type === "personal-rss" && !feed.reportValidity()) return false;
        if (!limit.reportValidity()) return false;
        saveWidget(tile, card, limit.value);
        return true;
      }
    });
  }

  const catalog = page.querySelector('#homepage-widget-catalog');
  const search = catalog.querySelector('[data-catalog-search]');
  const filters = [...catalog.querySelectorAll('[data-catalog-filter]')];
  const tiles = [...catalog.querySelectorAll('.homepage-catalog-tile')];
  const normalize = text => text.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  function filter(category) {
    filters.forEach(button => button.setAttribute('aria-pressed', button.dataset.catalogFilter === category));
    const query = normalize(search.value.trim());
    tiles.forEach(tile => {
      tile.hidden = (category !== 'all' && tile.dataset.category !== category) ||
          !normalize(tile.querySelector('.homepage-catalog-name').textContent).includes(query);
    });
    catalog.querySelector('[data-catalog-message]').textContent = tiles.every(tile => tile.hidden)
        ? page.dataset.emptyCatalog : '';
  }
  filters.forEach(button => button.onclick = () => filter(button.dataset.catalogFilter));
  search.oninput = () => filter(filters.find(button => button.getAttribute('aria-pressed') === 'true').dataset.catalogFilter);
  page.querySelector('.personal-add').onclick = () => {
    search.value = '';
    filter('all');
    catalog.showModal();
  };
  tiles.forEach(tile => tile.onclick = () => {
    if (tile.getAttribute('aria-disabled') === 'true') return;
    catalog.close();
    open(tile, null);
  });
  page.addEventListener('click', event => {
    const button = event.target.closest('.personal-controls button');
    if (!button) return;
    const card = button.closest('.personal-card');
    if (button.dataset.action === 'remove') {
      card.remove();
      save();
    } else if (button.dataset.action === 'edit') open(tiles.find(tile => tile.dataset.id === card.dataset.template), card);
  });
  page.addEventListener('dragstart', event => {
    if (!event.target.matches('[data-action=move]')) return;
    dragged = event.target.closest('.personal-card');
    event.dataTransfer.setData('text/plain', dragged.dataset.id);
    event.dataTransfer.effectAllowed = 'move';
    event.dataTransfer.setDragImage(dragged, 20, 20);
  });
  function clearMarker() {
    if (marker) delete marker.dataset.drop;
    marker = null;
  }
  function destination(event) {
    const zone = event.target.closest('.homepage-layout-zone');
    if (!columns.includes(zone)) return null;
    const before = [...zone.children].find(card => {
      const rect = card.getBoundingClientRect();
      return event.clientY < rect.top + rect.height / 2;
    });
    return {zone, before};
  }
  page.addEventListener('dragover', event => {
    if (!dragged) return;
    clearMarker();
    const dest = destination(event);
    if (!dest) return;
    event.preventDefault();
    marker = dest.before || dest.zone.lastElementChild || dest.zone;
    marker.dataset.drop = dest.before ? 'before' : 'after';
  });
  page.addEventListener('dragend', () => { clearMarker(); dragged = null; });
  page.addEventListener('drop', event => {
    if (!dragged) return;
    const dest = destination(event);
    if (!dest) return;
    event.preventDefault();
    clearMarker();
    dest.zone.insertBefore(dragged, dest.before || null);
    dragged = null;
    save();
  });
});
