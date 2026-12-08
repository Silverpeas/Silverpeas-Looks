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
  $(function() {
    $('.homepage-news-carousel .rslides').each(function() {
      const slider = $(this);
      if (!slider.data('homepage-carousel-ready')) {
        slider.data('homepage-carousel-ready', true);
        const slides = Array.from(this.children);
        const manual = this.dataset.manual === 'true';
        const controls = manual && this.parentElement.querySelector('.homepage-news-slider-controls');
        const position = controls && controls.querySelector('span');
        const setActiveSlide = (active) => {
          slides.forEach((slide, index) => {
            slide.inert = index !== active;
          });
          if (position) {
            position.textContent = (active + 1) + ' / ' + slides.length;
          }
        };
        setActiveSlide(0);
        slider.responsiveSlides({auto: !manual, pager: !manual, nav: true, navContainer: controls,
          prevText: this.dataset.previous, nextText: this.dataset.next, speed: 500,
          pause: true, timeout: 6000, namespace: 'centered-btns', before: setActiveSlide});
        if (controls) {
          controls.hidden = false;
        }
      }
    });
  });
});
