<%--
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
 --%>
<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<c:choose>
  <c:when test="${param.kind == 'spaces'}">
    <c:url value="/look/jsp/spaceHomePage.jsp" var="homeUrl"><c:param name="SpaceId" value="${homepageBaseOwner}"/></c:url>
  </c:when>
  <c:otherwise><c:url value="/look/jsp/Main.jsp" var="homeUrl"/></c:otherwise>
</c:choose>
<c:url value="/AuroraHomepageContent" var="manageUrl">
  <c:param name="action" value="manage"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addUrl">
  <c:param name="action" value="editor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addNewsUrl">
  <c:param name="action" value="newsEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newNewsWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addMediasUrl">
  <c:param name="action" value="mediasEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newMediasWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addPublicationsUrl">
  <c:param name="action" value="publicationsEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newPublicationsWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addEphemerisUrl">
  <c:param name="action" value="ephemerisEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newEphemerisWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addEventsUrl">
  <c:param name="action" value="eventsEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newEventsWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addRssUrl">
  <c:param name="action" value="rssEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newRssWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addFaqUrl">
  <c:param name="action" value="faqEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newFaqWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addUsersUrl">
  <c:param name="action" value="usersEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newUsersWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addSelectedUsersUrl">
  <c:param name="action" value="selectedUsersEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newSelectedUsersWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addWeatherUrl">
  <c:param name="action" value="weatherEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newWeatherWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addBookmarksUrl">
  <c:param name="action" value="bookmarksEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newBookmarksWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addSearchUrl">
  <c:param name="action" value="searchEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newSearchWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addSubscriptionsUrl">
  <c:param name="action" value="subscriptionsEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newSubscriptionsWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addShortcutsUrl">
  <c:param name="action" value="shortcutsEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newShortcutsWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addImageUrl">
  <c:param name="action" value="imageEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="widget" value="${newImageWidgetId}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addSpaceAdminsUrl">
  <c:param name="action" value="spaceAdminsEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="language" value="${homepageLanguage}"/>
  <c:param name="widget" value="${newSpaceAdminsWidgetId}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="addNavigationUrl">
  <c:param name="action" value="navigationEditor"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="language" value="${homepageLanguage}"/>
  <c:param name="widget" value="${newNavigationWidgetId}"/>
</c:url>
<view:sp-page>
  <view:sp-head-part>
    <view:script src="/look/jsp/js/homepage-management.js?version=15592-drop-v1"/>
    <link rel="stylesheet" href="<c:url value='/look/jsp/css/homepage-layout.css?version=15592-drop-v2'/>">
    <title>Modifier la page d’accueil</title>
    <view:link href="/look/jsp/css/homepage-content.css?version=15592-layout-v12"/>
  </view:sp-head-part>
  <view:sp-body-part cssClass="homepage-content-page">
    <view:browseBar>
      <view:browseBarElt label="Page d’accueil" link="${homeUrl}"/>
      <view:browseBarElt label="Configuration de l’accueil"/>
    </view:browseBar>
    <view:window>
      <view:frame>
        <main class="homepage-content-editor homepage-content-management" data-kind="${param.kind}" data-base-owner="<c:out value='${homepageBaseOwner}'/>" data-owner="<c:out value='${param.owner}'/>" data-language="${homepageLanguage}" data-csrf="<c:out value='${homepageCsrf}'/>" data-layout-revision="${homepageLayoutRevision}" data-endpoint="<c:url value='/AuroraHomepageContent'/>">
          <header class="homepage-management-header">
            <div>
              <h1>Modifier la page d’accueil</h1>
              <p class="homepage-introduction">Glissez les widgets pour les réordonner ou les déplacer vers une autre zone.</p>
            </div>
            <a class="homepage-management-action homepage-return" href="<c:out value='${homeUrl}'/>">Retour à la page d’accueil</a>
          </header>
          <p role="status" class="homepage-delete-status"></p>
          <details class="homepage-layout-panel homepage-audience-panel">
            <summary>Pages d’accueil par public</summary>
            <c:set var="homepagePreviewPath" value="${homepageKind == 'spaces' ? '/look/jsp/spaceHomePage.jsp' : '/look/jsp/Main.jsp'}"/>
            <form class="homepage-audience-form" action="<c:url value='/AuroraHomepageContent'/>" method="post">
              <input type="hidden" name="action" value="saveGroupVariants">
              <input type="hidden" name="kind" value="${homepageKind}">
              <input type="hidden" name="owner" value="<c:out value='${homepageOwner}'/>">
              <input type="hidden" name="language" value="${homepageLanguage}">
              <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
              <c:if test="${param.groupsSaved == 'true'}">
                <p role="status" class="homepage-audience-help">Groupes enregistrés.</p>
              </c:if>
              <p id="homepage-group-help" class="homepage-audience-help">La liste définit la priorité. Si un utilisateur appartient à plusieurs groupes, la première page correspondante s’affiche. L’accueil par défaut s’affiche lorsqu’aucun groupe ne correspond.</p>
              <div class="homepage-audience-picker">
                <label for="homepage-group-search">Rechercher et ajouter un groupe</label>
                <input type="search" id="homepage-group-search" autocomplete="off"
                       role="combobox" aria-autocomplete="list" aria-expanded="false"
                       aria-controls="homepage-group-suggestions">
                <ul id="homepage-group-suggestions" role="listbox" aria-label="Groupes disponibles" hidden>
                  <c:forEach items="${homepageAvailableGroups}" var="group" varStatus="option">
                    <li id="homepage-group-option-${option.index}" role="option" aria-selected="false"
                        data-group-id="<c:out value='${group.id}'/>" data-name="<c:out value='${group.name}'/>" hidden>
                      <c:out value="${group.name}"/> <small>(<c:out value="${group.id}"/>)</small>
                    </li>
                  </c:forEach>
                </ul>
              </div>
              <span id="homepage-group-reorder-help" hidden>Utilisez les flèches haut et bas pour modifier la priorité.</span>
              <ol class="homepage-audience-priorities" role="list" aria-label="Pages d’accueil" aria-describedby="homepage-group-help">
                <c:url value="/AuroraHomepageContent" var="defaultHomepageEditor">
                  <c:param name="action" value="manage"/>
                  <c:param name="kind" value="${homepageKind}"/>
                  <c:param name="owner" value="${homepageBaseOwner}"/>
                  <c:param name="language" value="${homepageLanguage}"/>
                </c:url>
                <c:url value="${homepagePreviewPath}" var="defaultHomepagePreview">
                  <c:if test="${homepageKind == 'spaces'}">
                    <c:param name="SpaceId" value="${homepageBaseOwner}"/>
                  </c:if>
                  <c:param name="auroraHomepagePreview" value="${homepageBaseOwner}"/>
                </c:url>
                <li class="homepage-audience-default">
                  <a class="homepage-audience-page" href="<c:out value='${defaultHomepageEditor}'/>"
                     ${empty homepageSelectedGroup ? 'aria-current="page"' : ''}>Accueil par défaut</a>
                  <a class="homepage-audience-icon" href="<c:out value='${defaultHomepagePreview}'/>" target="_blank" rel="noopener"
                     aria-label="Prévisualiser l’accueil par défaut dans un nouvel onglet" title="Prévisualiser dans un nouvel onglet">
                    <svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2">
                      <path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7-10-7-10-7Z"/>
                      <circle cx="12" cy="12" r="3"/>
                    </svg>
                  </a>
                </li>
                <c:forEach items="${homepageGroups}" var="homepageGroup">
                  <c:set var="groupHomepageOwner" value="${homepageBaseOwner}~${homepageGroup.key}"/>
                  <c:url value="/AuroraHomepageContent" var="groupHomepageEditor">
                    <c:param name="action" value="manage"/>
                    <c:param name="kind" value="${homepageKind}"/>
                    <c:param name="owner" value="${groupHomepageOwner}"/>
                    <c:param name="language" value="${homepageLanguage}"/>
                  </c:url>
                  <c:url value="${homepagePreviewPath}" var="groupHomepagePreview">
                    <c:if test="${homepageKind == 'spaces'}">
                      <c:param name="SpaceId" value="${homepageBaseOwner}"/>
                    </c:if>
                    <c:param name="auroraHomepagePreview" value="${groupHomepageOwner}"/>
                  </c:url>
                  <li data-group-id="<c:out value='${homepageGroup.key}'/>">
                    <button type="button" class="homepage-audience-icon" data-group-action="move"
                            aria-label="Réordonner le groupe" aria-describedby="homepage-group-reorder-help" title="Réordonner">
                      <svg viewBox="0 0 24 24" aria-hidden="true" fill="currentColor">
                        <circle cx="9" cy="5" r="1.5"/><circle cx="15" cy="5" r="1.5"/>
                        <circle cx="9" cy="12" r="1.5"/><circle cx="15" cy="12" r="1.5"/>
                        <circle cx="9" cy="19" r="1.5"/><circle cx="15" cy="19" r="1.5"/>
                      </svg>
                    </button>
                    <a class="homepage-audience-page" data-group-name href="<c:out value='${groupHomepageEditor}'/>"
                       ${homepageSelectedGroup == homepageGroup.key ? 'aria-current="page"' : ''}><c:out value="${homepageGroup.value}"/></a>
                    <a class="homepage-audience-icon" href="<c:out value='${groupHomepagePreview}'/>" target="_blank" rel="noopener"
                       aria-label="Prévisualiser dans un nouvel onglet : <c:out value='${homepageGroup.value}'/>" title="Prévisualiser dans un nouvel onglet">
                      <svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2">
                        <path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7-10-7-10-7Z"/>
                        <circle cx="12" cy="12" r="3"/>
                      </svg>
                    </a>
                    <button type="button" class="homepage-audience-icon" data-group-action="remove"
                            aria-label="Retirer le groupe" title="Retirer le groupe">
                      <svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2">
                        <path d="m6 6 12 12M18 6 6 18"/>
                      </svg>
                    </button>
                  </li>
                </c:forEach>
              </ol>
              <template data-group-row>
                <li>
                  <button type="button" class="homepage-audience-icon" data-group-action="move"
                          aria-label="Réordonner le groupe" aria-describedby="homepage-group-reorder-help" title="Réordonner">
                    <svg viewBox="0 0 24 24" aria-hidden="true" fill="currentColor">
                      <circle cx="9" cy="5" r="1.5"/><circle cx="15" cy="5" r="1.5"/>
                      <circle cx="9" cy="12" r="1.5"/><circle cx="15" cy="12" r="1.5"/>
                      <circle cx="9" cy="19" r="1.5"/><circle cx="15" cy="19" r="1.5"/>
                    </svg>
                  </button>
                  <span class="homepage-audience-page" data-group-name></span>
                  <small class="homepage-audience-pending">À enregistrer</small>
                  <button type="button" class="homepage-audience-icon" data-group-action="remove"
                          aria-label="Retirer le groupe" title="Retirer le groupe">
                    <svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2">
                      <path d="m6 6 12 12M18 6 6 18"/>
                    </svg>
                  </button>
                </li>
              </template>
              <p class="homepage-audience-help" role="status" data-group-status></p>
              <input type="hidden" name="groups">
              <button class="homepage-management-action homepage-management-action-primary" type="submit" disabled>Enregistrer les groupes</button>
            </form>
          </details>
          <dialog class="homepage-delete-dialog" aria-labelledby="homepage-delete-title">
            <h2 id="homepage-delete-title">Supprimer ce widget ?</h2>
            <p>Le widget sera retiré de la page d’accueil dans toutes les langues.</p>
            <div class="homepage-delete-dialog-actions">
              <button type="button" class="simple-button" data-delete-cancel>Annuler</button>
              <button type="button" class="sp_button" data-delete-confirm>Supprimer</button>
            </div>
          </dialog>
          <c:if test="${param.templateResult == 'savePageTemplate'}">
            <p role="status">Le gabarit a été enregistré.</p>
          </c:if>
          <c:if test="${param.templateResult == 'applyPageTemplate'}">
            <p role="status">Le gabarit a été appliqué. Vérifiez les liens, les sources et les images de cette page.</p>
          </c:if>
          <section class="homepage-layout-panel" aria-labelledby="homepage-appearance-title">
            <h2 id="homepage-appearance-title">Apparence</h2>
            <c:if test="${param.appearanceResult == 'applied'}">
              <p role="status">L’apparence a été appliquée.</p>
            </c:if>
            <c:if test="${param.appearanceResult == 'widthSaved'}">
              <p role="status">La largeur du contenu a été enregistrée.</p>
            </c:if>
            <form class="homepage-layout-form" method="post" action="<c:url value='/AuroraHomepageContent'/>">
              <input type="hidden" name="action" value="applyAppearance">
              <input type="hidden" name="kind" value="${homepageKind}">
              <input type="hidden" name="owner" value="<c:out value='${homepageOwner}'/>">
              <input type="hidden" name="language" value="<c:out value='${homepageLanguage}'/>">
              <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
              <input type="hidden" name="revision" value="<c:out value='${homepageCssRevision}'/>">
              <div class="homepage-layout-field">
                <label for="homepage-appearance-choice">Modèle d’apparence</label>
                <div class="homepage-layout-select">
                  <select id="homepage-appearance-choice" name="appearance" required>
                    <c:if test="${empty currentAppearance}">
                      <option value="" selected disabled>Apparence personnalisée</option>
                    </c:if>
                    <option value="default" ${currentAppearance == 'default' ? 'selected' : ''}>Par défaut</option>
                    <c:forEach items="${appearances}" var="appearance">
                      <option value="<c:out value='${appearance.id}'/>" ${currentAppearance == appearance.id ? 'selected' : ''}><c:out value="${appearance.name}"/></option>
                    </c:forEach>
                  </select>
                </div>
              </div>
              <button class="homepage-management-action" type="submit">Appliquer l’apparence</button>
            </form>
            <c:if test="${homepageKind == 'spaces'}">
              <form class="homepage-layout-form" method="post" action="<c:url value='/AuroraHomepageContent'/>">
                <input type="hidden" name="action" value="saveContentWidth">
                <input type="hidden" name="kind" value="${homepageKind}">
                <input type="hidden" name="owner" value="<c:out value='${homepageOwner}'/>">
                <input type="hidden" name="language" value="<c:out value='${homepageLanguage}'/>">
                <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
                <div class="homepage-layout-field">
                  <label for="homepage-content-width">Largeur du contenu</label>
                  <div class="homepage-layout-select">
                    <select id="homepage-content-width" name="contentWidth">
                      <option value="appearance" ${homepageContentWidth == 'appearance' ? 'selected' : ''}>Selon l’apparence</option>
                      <option value="centered" ${homepageContentWidth == 'centered' ? 'selected' : ''}>Centrée</option>
                      <option value="full" ${homepageContentWidth == 'full' ? 'selected' : ''}>Pleine largeur</option>
                    </select>
                  </div>
                </div>
                <div class="homepage-layout-field" id="homepage-content-max-width-field"
                     ${homepageContentWidth == 'centered' ? '' : 'hidden'}>
                  <label for="homepage-content-max-width">Largeur maximale (px)</label>
                  <input id="homepage-content-max-width" type="number" name="contentMaxWidth"
                         min="1" max="2147483647" step="1" value="${homepageContentMaxWidth}" required
                         ${homepageContentWidth == 'centered' ? '' : 'disabled'}>
                </div>
                <button class="homepage-management-action" type="submit">Appliquer la largeur</button>
              </form>
            </c:if>
          </section>
          <section class="homepage-layout-panel" aria-labelledby="homepage-layout-title">
            <div class="homepage-catalog-header">
              <h2 id="homepage-layout-title">Disposition de la page</h2>
              <button type="button" class="homepage-management-action" data-open-catalog
                      aria-haspopup="dialog" aria-controls="homepage-widget-catalog">Catalogue de widgets</button>
            </div>
            <form class="homepage-layout-form" data-active-preset="${homepageActiveLayoutPreset}">
              <div class="homepage-layout-field">
                <label for="homepage-layout-preset">Disposition</label>
                <div class="homepage-layout-select">
                  <select id="homepage-layout-preset">
                    <c:if test="${empty homepageActiveLayoutPreset}"><option value="" disabled>Choisir une disposition</option></c:if>
                    <c:forEach items="${homepageLayoutPresets}" var="preset">
                      <option value="${preset.id}" ${preset.id eq homepageActiveLayoutPreset ? 'selected' : ''}><c:out value="${preset.label}"/></option>
                    </c:forEach>
                  </select>
                </div>
              </div>
              <button type="submit" class="homepage-management-action homepage-management-action-primary" disabled>Enregistrer</button>
              <button type="button" class="homepage-management-action" data-layout-reset disabled>Annuler</button>
            </form>
            <div class="homepage-layout homepage-layout-preview" role="region" aria-label="Aperçu de la disposition"></div>
            <c:forEach items="${homepageLayoutPresets}" var="preset">
              <template data-layout-preset="${preset.id}" data-layout-definition="${preset.definition}"
                  data-row-gap="${preset.layout.rowGap}" data-column-gap="${preset.layout.columnGap}">
                <c:forEach items="${preset.layout.rows}" var="row">
                  <div class="homepage-layout-row" style="--homepage-layout-tracks: ${row.tracks}">
                    <c:forEach items="${row.zones}" var="zone">
                      <div class="homepage-layout-zone" data-preview-zone="${zone.id}"></div>
                    </c:forEach>
                  </div>
                </c:forEach>
              </template>
            </c:forEach>
          </section>
          <c:if test="${not empty pageTemplates}">
            <section class="homepage-layout-panel" aria-labelledby="homepage-template-title">
              <h2 id="homepage-template-title">Gabarit de page d’accueil</h2>
              <c:choose>
                <c:when test="${canApplyPageTemplate}">
                  <form class="homepage-layout-form" method="post" action="<c:url value='/AuroraHomepageContent'/>">
                    <input type="hidden" name="kind" value="${homepageKind}">
                    <input type="hidden" name="owner" value="<c:out value='${homepageOwner}'/>">
                    <input type="hidden" name="language" value="<c:out value='${homepageLanguage}'/>">
                    <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
                    <input type="hidden" name="action" value="applyPageTemplate">
                    <div class="homepage-layout-field">
                      <label for="homepage-template-choice">Gabarit</label>
                      <div class="homepage-layout-select">
                        <select id="homepage-template-choice" name="template" required>
                          <option value="">Choisir un gabarit</option>
                          <c:forEach items="${pageTemplates}" var="template">
                            <option value="<c:out value='${template.id}'/>"><c:out value="${template.name}"/></option>
                          </c:forEach>
                        </select>
                      </div>
                    </div>
                    <button class="homepage-management-action" type="submit">Appliquer le gabarit</button>
                  </form>
                </c:when>
                <c:otherwise>
                  <p>Les gabarits peuvent être appliqués à une page d’accueil sans configuration enregistrée.</p>
                </c:otherwise>
              </c:choose>
            </section>
          </c:if>
          <template class="homepage-widget-source">
            <c:forEach items="${homepageWidgets}" var="widget">
              <c:url value="/AuroraHomepageContent" var="editUrl">
                <c:param name="action" value="${widget.type == 'medias' ? 'mediasEditor' : widget.type == 'selectedUsers' ? 'selectedUsersEditor' : widget.type == 'spaceAdmins' ? 'spaceAdminsEditor' : widget.type == 'image' ? 'imageEditor' : widget.type == 'navigation' ? 'navigationEditor' : widget.type == 'weather' ? 'weatherEditor' : widget.type == 'bookmarks' ? 'bookmarksEditor' : widget.type == 'search' ? 'searchEditor' : widget.type == 'news' ? 'newsEditor' : (widget.type == 'publications' ? 'publicationsEditor' : (widget.type == 'ephemeris' ? 'ephemerisEditor' : (widget.type == 'events' ? 'eventsEditor' : (widget.type == 'rss' ? 'rssEditor' : (widget.type == 'faq' ? 'faqEditor' : (widget.type == 'users' ? 'usersEditor' : (widget.type == 'subscriptions' ? 'subscriptionsEditor' : (widget.type == 'shortcuts' ? 'shortcutsEditor' : 'editor'))))))))}"/>
                <c:param name="kind" value="${param.kind}"/>
                <c:param name="owner" value="${param.owner}"/>
                <c:param name="widget" value="${widget.id}"/>
                <c:param name="language" value="${homepageLanguage}"/>
              </c:url>
              <c:set var="deleteButton"><button type="button" class="homepage-delete-widget" aria-label="Supprimer le widget" title="Supprimer le widget" data-widget="<c:out value='${widget.id}'/>" data-revision="<c:out value='${widget.revision}'/>" data-kind="<c:out value='${param.kind}'/>" data-owner="<c:out value='${param.owner}'/>" data-language="<c:out value='${homepageLanguage}'/>">Supprimer</button></c:set>
              <li class="homepage-widget-card" data-widget="<c:out value='${widget.id}'/>"
                  data-type="<c:out value='${widget.type}'/>" data-revision="<c:out value='${widget.revision}'/>"
                  data-enabled="${widget.enabled}" data-zone="<c:out value='${widget.zone}'/>">
                <span class="homepage-widget-handle" draggable="true">
                  <span class="homepage-widget-icon"></span>
                  <span><c:out value="${empty widget.title ? 'Widget sans titre' : widget.title}"/></span>
                </span>
                <span class="homepage-widget-hidden-label">Masqué</span>
                <details class="homepage-widget-menu">
                  <summary aria-label="Actions pour <c:out value='${widget.title}'/>">⋯</summary>
                  <div class="homepage-widget-menu-actions">
                    <a href="<c:out value='${editUrl}'/>">Modifier</a>
                    <button type="button" data-widget-visibility></button>
                    <label>Déplacer vers <select data-widget-zone></select></label>
                    <button type="button" data-widget-step="-1">Monter</button>
                    <button type="button" data-widget-step="1">Descendre</button>
                    ${deleteButton}
                  </div>
                </details>
              </li>
            </c:forEach>
          </template>
          <dialog id="homepage-widget-catalog" class="homepage-catalog" aria-labelledby="homepage-catalog-title">
            <div class="homepage-catalog-toolbar">
              <div class="homepage-catalog-header">
                <h2 id="homepage-catalog-title">Catalogue de widgets</h2>
                <form method="dialog">
                  <button class="homepage-catalog-icon" aria-label="Fermer le catalogue" title="Fermer le catalogue">×</button>
                </form>
              </div>
              <label class="homepage-catalog-search">Rechercher un widget
                <input type="search" data-catalog-search autofocus>
              </label>
              <div class="homepage-catalog-filters" role="group" aria-label="Catégories de widgets">
                <button type="button" class="simple-button" data-catalog-filter="all" aria-pressed="true">Tous</button>
                <button type="button" class="simple-button" data-catalog-filter="content" aria-pressed="false">Contenus</button>
                <button type="button" class="simple-button" data-catalog-filter="community" aria-pressed="false">Vie collective</button>
                <button type="button" class="simple-button" data-catalog-filter="services" aria-pressed="false">Pratique</button>
              </div>
              <p class="homepage-catalog-message" data-catalog-message role="status"></p>
            </div>
            <div class="homepage-catalog-list">
              <c:if test="${param.kind == 'spaces'}">
                <a class="homepage-catalog-tile" data-category="community" data-widget-type="spaceAdmins" href="<c:out value='${addSpaceAdminsUrl}'/>">
                  <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true" focusable="false"><circle cx="9" cy="7" r="4"/><path d="M2 21v-3a7 7 0 0 1 14 0v3 M17 3a4 4 0 0 1 0 8 M19 14a6 6 0 0 1 3 5v2"/></svg>
                  <span class="homepage-catalog-name">Responsables de l’espace</span>
                  <span class="homepage-catalog-description">Identifiez les personnes responsables de cet espace.</span>
                  <span class="homepage-catalog-add" aria-hidden="true">+</span>
                </a>
                <a class="homepage-catalog-tile" data-category="services" data-widget-type="navigation" href="<c:out value='${addNavigationUrl}'/>">
                  <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true" focusable="false"><path d="M9 3h6v5H9z M3 16h6v5H3z M15 16h6v5h-6z M12 8v4 M6 16v-4h12v4"/></svg>
                  <span class="homepage-catalog-name">Navigation</span>
                  <span class="homepage-catalog-description">Donnez accès aux applications et aux sous-espaces de cet espace.</span>
                  <span class="homepage-catalog-add" aria-hidden="true">+</span>
                </a>
              </c:if>
              <a class="homepage-catalog-tile" data-category="content" data-widget-type="html" href="<c:out value='${addUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M4 4h16v16H4z M8 8h8 M8 12h8 M8 16h4"/></svg>
                <span class="homepage-catalog-name">Zone libre</span>
                <span class="homepage-catalog-description">Composez un contenu avec du texte, des images et des liens.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <a class="homepage-catalog-tile" data-category="content" data-widget-type="news" href="<c:out value='${addNewsUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M4 4h16v16H4z M8 8h3v4H8z M14 8h3 M14 12h3 M8 16h9"/></svg>
                <span class="homepage-catalog-name">Actualités</span>
                <span class="homepage-catalog-description">Mettez en avant les nouvelles de votre organisation.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <a class="homepage-catalog-tile" data-category="content" data-widget-type="medias" href="<c:out value='${addMediasUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M3 4h18v16H3z M3 16l5-5 4 4 3-3 6 6 M16 8h1"/></svg>
                <span class="homepage-catalog-name">Derniers médias des galeries</span>
                <span class="homepage-catalog-description">Présentez les nouveaux médias d’un espace ou d’une galerie.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <a class="homepage-catalog-tile" data-category="content" data-widget-type="publications" href="<c:out value='${addPublicationsUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M6 3h8l4 4v14H6z M14 3v5h4 M9 12h6 M9 16h6"/></svg>
                <span class="homepage-catalog-name">Dernières publications</span>
                <span class="homepage-catalog-description">Retrouvez les documents récemment publiés.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <c:if test="${param.kind != 'spaces'}"><a class="homepage-catalog-tile" data-category="content" data-widget-type="rss" href="<c:out value='${addRssUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M5 5a14 14 0 0 1 14 14 M5 11a8 8 0 0 1 8 8 M5 18h1v1H5z"/></svg>
                <span class="homepage-catalog-name">Flux RSS</span>
                <span class="homepage-catalog-description">Suivez les nouveautés de vos sources externes.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a></c:if>
              <c:if test="${param.kind != 'spaces'}"><a class="homepage-catalog-tile" data-category="content" data-widget-type="subscriptions" href="<c:out value='${addSubscriptionsUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M6 16V9a6 6 0 0 1 12 0v7l2 2H4z M10 21h4"/></svg>
                <span class="homepage-catalog-name">Actualités des abonnements</span>
                <span class="homepage-catalog-description">Regroupez les nouveautés suivies par chaque utilisateur.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a></c:if>
              <a class="homepage-catalog-tile" data-category="community" data-widget-type="events" href="<c:out value='${addEventsUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M4 5h16v16H4z M8 3v4 M16 3v4 M4 10h16 M8 14h3 M8 17h6"/></svg>
                <span class="homepage-catalog-name">Prochains événements</span>
                <span class="homepage-catalog-description">Affichez les rendez-vous à venir.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <a class="homepage-catalog-tile" data-category="community" data-widget-type="users" href="<c:out value='${addUsersUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M8 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M2 21v-2a6 6 0 0 1 12 0v2 M19 8v6 M16 11h6"/></svg>
                <span class="homepage-catalog-name">${param.kind == 'spaces' ? 'Nouveaux utilisateurs de l’espace' : 'Bienvenue à'}</span>
                <span class="homepage-catalog-description">${param.kind == 'spaces' ? 'Présentez les nouveaux utilisateurs ayant accès à cet espace.' : 'Présentez les nouveaux utilisateurs de la plateforme.'}</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <a class="homepage-catalog-tile" data-category="community" data-widget-type="selectedUsers" href="<c:out value='${addSelectedUsersUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M8 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M2 21v-2a6 6 0 0 1 12 0v2 M19 8v6 M16 11h6"/></svg>
                <span class="homepage-catalog-name">Utilisateurs sélectionnés</span>
                <span class="homepage-catalog-description">Mettez en avant les personnes de votre choix sur la page d’accueil.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <c:if test="${param.kind != 'spaces'}"><a class="homepage-catalog-tile" data-category="community" data-widget-type="faq" href="<c:out value='${addFaqUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M3 4h18v14H9l-6 4z M9 9a3 3 0 1 1 5 2l-2 1v1 M12 15v1"/></svg>
                <span class="homepage-catalog-name">FAQ</span>
                <span class="homepage-catalog-description">Donnez accès aux questions et réponses utiles.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a></c:if>
              <a class="homepage-catalog-tile" data-category="content" data-widget-type="image" href="<c:out value='${addImageUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="8" cy="8" r="1.5"/><path d="m3 17 5-5 4 4 4-6 5 7"/></svg>
                <span class="homepage-catalog-name">Image</span>
                <span class="homepage-catalog-description">Ajoutez une image, avec un lien si vous le souhaitez.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <a class="homepage-catalog-tile" data-category="services" data-widget-type="shortcuts" href="<c:out value='${addShortcutsUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M9 15l6-6 M8 17l-1 1a4 4 0 0 1-6-6l4-4a4 4 0 0 1 6 0 M16 7l1-1a4 4 0 0 1 6 6l-4 4a4 4 0 0 1-6 0"/></svg>
                <span class="homepage-catalog-name">Raccourcis</span>
                <span class="homepage-catalog-description">Proposez des liens utiles sur la page d’accueil.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <a class="homepage-catalog-tile" data-category="services" data-widget-type="search" href="<c:out value='${addSearchUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M10 3a7 7 0 1 0 0 14 7 7 0 0 0 0-14 M15 15l6 6"/></svg>
                <span class="homepage-catalog-name">Recherche</span>
                <span class="homepage-catalog-description">Recherchez par plan de classement ou avec un formulaire avancé.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a>
              <c:if test="${param.kind != 'spaces'}"><a class="homepage-catalog-tile" data-category="services" data-widget-type="bookmarks" href="<c:out value='${addBookmarksUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M6 3h12v18l-6-4-6 4z"/></svg>
                <span class="homepage-catalog-name">Favoris personnels</span>
                <span class="homepage-catalog-description">Retrouvez les favoris propres à chaque utilisateur.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a></c:if>
              <c:if test="${param.kind != 'spaces'}"><a class="homepage-catalog-tile" data-category="services" data-widget-type="ephemeris" href="<c:out value='${addEphemerisUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M12 3v3 M12 18v3 M3 12h3 M18 12h3 M5 5l2 2 M17 17l2 2 M5 19l2-2 M17 7l2-2 M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8"/></svg>
                <span class="homepage-catalog-name">Éphémérides</span>
                <span class="homepage-catalog-description">Affichez les informations et les fêtes du jour.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a></c:if>
              <c:if test="${param.kind != 'spaces'}"><a class="homepage-catalog-tile" data-category="services" data-widget-type="weather" href="<c:out value='${addWeatherUrl}'/>">
                <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M8 16a5 5 0 1 1 9-4h1a4 4 0 0 1 0 8H7a4 4 0 1 1 1-8 M5 3v2 M1 7l2 1 M10 3l-1 2"/></svg>
                <span class="homepage-catalog-name">Météo</span>
                <span class="homepage-catalog-description">Consultez les prévisions des villes configurées.</span>
                <span class="homepage-catalog-add" aria-hidden="true">+</span>
              </a></c:if>
            </div>
          </dialog>
        </main>
      </view:frame>
    </view:window>
  </view:sp-body-part>
</view:sp-page>
