/*
 * Copyright (C) 2000 - 2026 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
whenSilverpeasReady(function() {
  const form = document.getElementById('homepage-search-form');
  if (!form) { return; }
  const widget = window.frameElement?.closest('.homepage-search');
  if (widget) {
    const title = widget.querySelector('h4') || widget;
    form.style.setProperty('--homepage-search-text',
        widget.ownerDocument.defaultView.getComputedStyle(title).color);
  }
  if (form.dataset.mode === 'taxonomy') {
    const taxonomy = $('#used_pdc');
    taxonomy.pdc('used', {...(form.dataset.spaceId ? {workspace: form.dataset.spaceId} : {}), axisTypeDisplay: false, labelInsideSelect: form.dataset.labelsInside === 'true'});
    if (form.dataset.labelsInside !== 'true') {
      const axes = taxonomy[0];
      const labelEmptyOptions = function() {
        axes.querySelectorAll('option.no-value:not(:disabled)').forEach(function(option) {
          if (!option.textContent.trim()) {
            option.textContent = form.dataset.noFilter;
          }
        });
      };
      new MutationObserver(labelEmptyOptions).observe(axes, {childList: true, subtree: true});
      labelEmptyOptions();
    }
    form.addEventListener('submit', function() {
      const values = taxonomy.pdc('selectedValues');
      form.elements.AxisValueCouples.value = values.length ? values.flatten() : '';
    });
  }
});
