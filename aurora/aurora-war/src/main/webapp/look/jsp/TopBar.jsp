<%@ taglib uri="jakarta.tags.core" prefix="c"%>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt"%>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view"%>
<%@ taglib uri="silverpeas.tags.silverFunctions" prefix="silfn" %>
<%@ taglib tagdir="/WEB-INF/tags/silverpeas/util" prefix="viewTags" %>

<c:set var="lookHelper" value="${sessionScope.Silverpeas_LookHelper}" />
<c:set var="currentHeading" value="${lookHelper.spaceId}"/>
<c:set var="mainItems" value="${lookHelper.bannerMainItems}"/>
<c:set var="apps" value="${lookHelper.applications}"/>
<c:set var="projects" value="${lookHelper.projects}"/>
<c:set var="settings" value="${lookHelper.lookSettings}"/>
<c:set var="directoryURL" value="${lookHelper.directoryURL}"/>
<c:set var="directoryDomains" value="${lookHelper.directoryDomains}"/>
<c:set var="directoryDomainIds" value="${lookHelper.directoryDomainIds}"/>
<c:set var="directoryGroups" value="${lookHelper.directoryGroups}"/>
<c:set var="displayConnectedUsers" value="${lookHelper.connectedUsersDisplayEnabled}"/>
<c:set var="displayDirectory" value="${lookHelper.directoryDisplayEnabled}"/>
<c:set var="displayBookmark" value="${lookHelper.bookmarkDisplayEnabled}"/>
<c:set var="isAnonymous" value="${lookHelper.anonymousUser}"/>
<c:set var="isAccessGuest" value="${lookHelper.accessGuest}"/>
<c:set var="anonymousMode" value=""/>

<c:set var="shortcuts" value="${lookHelper.toolsShortcuts}"/>
<c:set var="bookmarks" value="${lookHelper.bookmarks}"/>
<c:set var="extraJavascript" value="${settings.extraJavascriptForBanner}"/>

<c:if test="${isAnonymous}">
  <c:set var="anonymousMode" value="anonymousMode"/>
</c:if>
<c:url var="urlLogin" value="/Login"/>

<c:choose>
  <c:when test="${lookHelper == null or lookHelper.localizedBundle == null}">
    <script type="text/javascript">
      top.location = '${urlLogin}';
    </script>
  </c:when>
  <c:otherwise>

    <view:setBundle bundle="${lookHelper.localizedBundle}"/>

    <fmt:message var="labelConnectedUser" key="look.banner.connected.user.one"/>
    <fmt:message var="labelConnectedUsers" key="look.banner.connected.user.many"/>

    <fmt:message var="labelProfile" key="look.banner.profile.title"/>
    <fmt:message var="labelProfileSettings" key="look.banner.profile.settings"/>
    <fmt:message var="labelProfileMySpace" key="look.banner.profile.myspace"/>
    <fmt:message var="labelProfileMyFeed" key="look.banner.profile.feed"/>

    <fmt:message var="labelLogout" key="look.banner.logout"/>
    <fmt:message var="labelProjects" key="look.banner.projects"/>
    <fmt:message var="labelApplications" key="look.banner.applications"/>

    <fmt:message var="labelBookmarks" key="look.home.bookmarks.title"/>

    <fmt:message var="labelHome" key="look.banner.home"/>
    <fmt:message var="labelMap" key="look.banner.map"/>
    <fmt:message var="labelHelp" key="look.banner.help"/>
    <fmt:message var="labelDirectory" key="look.banner.directory"/>
    <fmt:message var="labelBackoffice" key="look.banner.backoffice"/>
    <fmt:message var="labelLogin" key="look.banner.login"/>

    <fmt:message var="labelSearch" key="look.banner.search"/>
    <fmt:message var="labelSearchButton" key="look.banner.search.button"/>
    <fmt:message var="labelSearchPlaceholder" key="look.banner.search.input.placeholder"/>
    <fmt:message var="labelSearchDirectoryPlaceholder" key="look.banner.search.input.directory.placeholder"/>
    
    <fmt:message var="labelSearchAdvanced" key="look.banner.search.advanced"/>
    <fmt:message var="labelSearchHelp" key="look.banner.help"/>
    <fmt:message var="labelSearchResults" key="look.banner.search.lastresults"/>
    <fmt:message var="labelSearchPlatform" key="look.banner.search.scope.platform"/>
    <fmt:message var="labelSearchPlatformShort" key="look.banner.search.scope.platform.short"/>
    <fmt:message var="labelSearchDirectory" key="look.banner.search.scope.directory"/>
    <fmt:message var="labelSearchDirectoryShort" key="look.banner.search.scope.directory.short"/>

    <fmt:message var="labelUserNotifications" key="look.banner.notifications"/>
    <fmt:message var="labelUnreadUserNotification" key="look.banner.notifications.unread.one"/>
    <fmt:message var="labelUnreadUserNotifications" key="look.banner.notifications.unread.many"/>

    <c:set var="smartmenusSkin" value="sm-silverpeas"/>

    <view:includePlugin name="userSession"/>
    <view:includePlugin name="userNotification"/>
    <view:includePlugin name="basketSelection"/>
    <view:includePlugin name="ticker" />

    <view:loadScript src="js/jquery.smartmenus.min.js" jsPromiseName="smartMenuPromise"/>
    <link href="css/sm-core-css.css" rel="stylesheet" type="text/css" />
    <link href='css/${smartmenusSkin}/${smartmenusSkin}.css' rel='stylesheet' type='text/css' />

    <c:if test="${lookHelper.userDetail.accessAdmin}">
      <fmt:message var="adminTitle" key="look.home.admin.title"/>
      <fmt:message var="adminLayouts" key="look.home.admin.layouts"/>
      <fmt:message var="adminTemplates" key="look.home.admin.templates"/>
      <fmt:message var="adminAppearances" key="look.home.admin.appearances"/>
      <span id="aurora-homepage-admin-labels" hidden
            data-title="<c:out value='${adminTitle}'/>"
            data-layouts="<c:out value='${adminLayouts}'/>"
            data-templates="<c:out value='${adminTemplates}'/>"
            data-appearances="<c:out value='${adminAppearances}'/>"></span>
      <script defer src="<c:url value='/look/jsp/js/homepage-layout-admin-navigation.js?v=7'/>"></script>
    </c:if>
    <c:if test="${not empty extraJavascript}">
      <script type="text/javascript" src="${extraJavascript}"></script>
    </c:if>

    <script type="text/javascript">
      function goToHome() {
        selectHeading('home');
        spWindow.loadHomePage({
          "FromTopBar" : '1'
        });
      }

      function loadMap(spaceId) {
        changeBody(sp.url.format('/admin/jsp/Map.jsp', {
          SpaceId : spaceId
        }));
      }

      function getTopBarPage() {
        return "TopBar.jsp";
      }

      function selectHeading(id) {
        unselectHeadings();
        $('#'+id).addClass("selected");
      }

      function unselectHeadings() {
        $('#nav > ul > li').each(function(index) {
          $(this).removeClass("selected");
        });
      }

      function goToMainSpace(id) {
        selectHeading("space-"+id);
        spWindow.loadSpace(id);
      }

      function selectMainSpace(id) {
        $('#'+id).parents().map(function() {
          if ($(this).parent() && $(this).parent().attr("id") === "main-menu") {
            selectHeading($(this).attr("id"));
          }
        });
      }

      function goToSpace(id) {
        selectMainSpace("space-"+id);
        spWindow.loadSpace(id);
      }

      function goToSpaceApp(id) {
        selectMainSpace("app-"+id);
        spWindow.loadComponent(id);
      }

      function changeBody(url) {
        if (StringUtil.isDefined(url)) {
          unselectHeadings();
          spWindow.loadLink(webContext+url);
        }
      }

      function goToPersonalSpace() {
        unselectHeadings();
        spWindow.loadPersonalSpace();
      }

      function goToApplication(url) {
        unselectHeadings();
        changeBody(url);
        $("#application-select").val("");
      }

      function goToProject(projectSpaceId) {
        unselectHeadings();
        goToSpace(projectSpaceId);
        $("#project-select").val("");
      }

      function goToBookmark(select) {
        const url = select.value;
        const index = select.selectedIndex;
        const option = select.options[index];
        const target = $(option).attr("target");
        if (target === "true") {
          window.open(url, '_blank').focus();
        } else {
          goToApplication(url);
        }
        
         // Réinitialise la sélection sur "Mes favoris"
	setTimeout(function () {
	  select.selectedIndex = 0;
	}, 100);
      }

      function searchEngine() {
        if (document.searchForm.query.value !== "" || document.searchForm.queryDirectory.value !== "") {
          executeSearchActionToBodyPartTarget("AdvancedSearch", true);
        }
      }

      function advancedSearchEngine(){
        executeSearchActionToBodyPartTarget("ChangeSearchTypeToExpert", true);
      }

      function lastResultsSearchEngine(){
        executeSearchActionToBodyPartTarget("LastResults", false);
      }

      var searchEngineScope = "SearchEngineScope";
      var directoryScope = "DirectoryScope";
      var searchScope = searchEngineScope;

      function executeSearchActionToBodyPartTarget(action, hasToSerializeForm) {
        const urlParameters = hasToSerializeForm ? jQuery(document.searchForm).serializeFormJSON() : {};
        let url = "";
        if (searchScope === searchEngineScope) {
          url = sp.url.format(webContext + "/RpdcSearch/jsp/" + action, urlParameters);
        } else if (searchScope === directoryScope) {
          url = sp.url.format(webContext + "/Rdirectory/jsp/searchByKey", urlParameters);
        }
        spWindow.loadContent(url);
      }

      function jumpToUser(selectionUserAPI) {
        const userIds = selectionUserAPI.getSelectedUserIds();
        if (userIds.length) {
          const url = webContext + "/Rprofil/jsp/Main?userId=" + userIds[0];
          spWindow.loadContent(url);
        }
      }

      $("#inputSearchSwitchable").keypress(function(e) {
        if (e.which === 13) {
          e.preventDefault();
          searchEngine();
          return false;
        }
        return true;
      });

      whenSilverpeasReady(function() {
        <c:if test="${silfn:isDefined(currentHeading)}">
        selectHeading('space-${currentHeading}');
        </c:if>

        $('#select-user-group-queryDirectory').hide();

        $('#searchEngineScope').click(function() {
          searchScope = searchEngineScope;
          $(this).removeClass('off').addClass('on');
          $('#directoryScope').removeClass('on').addClass('off');
          $('#select-user-group-queryDirectory').hide();
          $('#lastResult-link-header').css('visibility', 'visible');
          $('#advancedSearch-link-header').css('visibility', 'visible');
          $('#query').show();
        });

        $('#directoryScope').click(function() {
          searchScope = directoryScope;
          $(this).removeClass('off').addClass('on');
          $('#searchEngineScope').removeClass('on').addClass('off');
          $('#select-user-group-queryDirectory').css('display', 'inline-block');
          $('#lastResult-link-header').css('visibility', 'hidden');
          $('#advancedSearch-link-header').css('visibility', 'hidden');
          $('#query').hide();
          // setting 'platform' query as 'directory' query
          const directoryInput = $("input[name='queryDirectory']");
          const query = directoryInput.val();
          if (query.isNotDefined()) {
            directoryInput.val($('#query').val())
          }
        });
        
        setTimeout(function() {
        	let label = " ${labelSearchDirectoryPlaceholder}";
  		$('input[name="queryDirectory"]').attr("placeholder", label);
	}, 1000);

        $('#show-menu-spacePerso').hover(function() {
          $('.spacePerso').show();
        }, function() {
        });

        $('.avatarName').hover(function() {

        }, function() {
          $('.spacePerso').hide();
        });

        <c:choose>
        <c:when test="${mainItems.stream().anyMatch(item -> item.dynamic)}">
        smartMenuPromise.then(function() {
          setTimeout(function() {
            $('#main-menu').smartmenus({
              subMenusMinWidth:"15em",
              subMenusMinWidth:"30em"
            });
            $('#nav').show();
          }, 0);
          spLayout.getBody().ready(function() {
            let __menuTimeout;
            const __enableMenu = function () {
              clearTimeout(__menuTimeout);
              $('#main-menu').smartmenus('enable');
            };
            spLayout.getBody().getContent().addEventListener('start-load', function() {
              $('#main-menu').smartmenus('disable', true);
              clearTimeout(__menuTimeout);
              __menuTimeout = setTimeout(__enableMenu, 3000);
            }, '__id__top-bar');
            spLayout.getBody().getContent().addEventListener('load', __enableMenu, '__id__top-bar');
          });
        });
        </c:when>
        <c:otherwise>
        $('#nav').show();
        </c:otherwise>
        </c:choose>
      });

      <c:if test="${displayConnectedUsers}">
      window.USERSESSION_PROMISE.then(function() {
        spUserSession.addEventListener('connectedUsersChanged', function(event) {
          const nb = event.detail.data.nb;
          const $container = jQuery("#connectedUsers");
          if (nb <= 0) {
            $container.hide();
          } else {
            let label = " ${labelConnectedUsers}";
            if (nb === 1) {
              label = " ${labelConnectedUser}";
            }
            $container.show();
            jQuery("a", $container).text(nb + label);
          }
        }, 'connectedUsersChanged@TopBar');
      });
      </c:if>
    </script>
    <viewTags:displayTicker/>
    <div class="header-container ${anonymousMode}">
      <div class="wrapper clearfix">
        <h1 class="title">Intranet</h1>
        <a id="logo-header" href="javascript:goToHome()"> <img alt="" src="${settings.logo}"
        />
        </a>
        <div id="topar-header">
          <div id="infoConnection">
            <c:if test="${isAnonymous}">
              <a href="${urlLogin}" id="login" class="sp_button logOn"><span>${labelLogin}</span></a>
            </c:if>
            <c:if test="${not isAnonymous}">
              <c:if test="${isAccessGuest}">
                <view:image type="avatar" id="avatar-img" alt="mon avatar" src="${lookHelper.userDetail.avatar}" />
              </c:if>
              <c:if test="${not isAccessGuest}">
                <a href="javascript:goToPersonalSpace()">
                  <view:image type="avatar" id="avatar-img" alt="mon avatar" src="${lookHelper.userDetail.avatar}" />
                </a>
              </c:if>
              <div class="avatarName">
                <div class="btn-header">
                  <c:if test="${isAccessGuest}">
                    ${lookHelper.userFullName}
                  </c:if>
                  <c:if test="${not isAccessGuest}">
                    <a title="${labelProfile}" href="javascript:goToPersonalSpace()">${lookHelper.userFullName}</a>
                  </c:if>
                  <a id="show-menu-spacePerso" href="#">Mon espace perso</a>
                </div>
                <div class="spacePerso">
                  <ul>
                    <c:if test="${not isAccessGuest}">
                      <li><a id="link-settings" href="javascript:changeBody('/RMyProfil/jsp/MyInfos')">${labelProfileSettings}</a> </li>
                      <li><a id="link-myspace" href="javascript:goToPersonalSpace()">${labelProfileMySpace}</a></li>
                      <li><a id="link-feed" href="javascript:changeBody('/RMyProfil/jsp/MyFeed')">${labelProfileMyFeed}</a></li>
                    </c:if>
                    <li><a id="link-logout" id="logOut-link" href="javascript:onClick=spUserSession.logout();">${labelLogout}</a> </li>
                  </ul>
                </div>
                <div id="btn-logout">
                  <a href="javascript:onClick=spUserSession.logout();">${labelLogout}</a>
                </div>
              </div>
              <c:if test="${not isAccessGuest}">
                <div id="topbar-user-notifications" class="silverpeas-user-notifications">
                  <silverpeas-user-notifications no-unread-label="${labelUserNotifications}"
                                                 one-unread-label="${labelUnreadUserNotification}"
                                                 several-unread-label="${labelUnreadUserNotifications}">
                    <div id="notification-count" class="btn-header"> <a href="javascript:void(0)"></a></div>
                  </silverpeas-user-notifications>
                </div>
                <div id="topbar-basket-selection" class="silverpeas-basket-selection">
                  <silverpeas-basket-selection v-on:api="setApi">
                    <div id="basket-selection" class="btn-header"><a href="javascript:void(0)"></a></div>
                  </silverpeas-basket-selection>
                </div>
                <script type="text/javascript">
                  whenSilverpeasReady(function() {
                    SpVue.createApp().mount('#topbar-user-notifications');
                    SpVue.createApp({
                      methods : {
                        setApi : function(api) {
                          window.spBasketSelectionApi = api;
                        }
                      }
                    }).mount('#topbar-basket-selection');
                  });
                </script>
              </c:if>
            </c:if>
            <c:if test="${not empty projects}">
              <div class="btn-header">
                <label class="select-header">
                  <select id="project-select" onchange="goToProject(this.value)">
                    <option selected="selected" value="">${labelProjects}</option>
                    <c:forEach var="project" items="${projects}">
                      <option value="${project.space.id}">${project.name}</option>
                    </c:forEach>
                  </select>
                </label>
              </div>
            </c:if>

            <c:if test="${not empty apps}">
              <div class="btn-header">
                <label class="select-header">
                  <select id="application-select" onchange="goToApplication(this.value)">
                    <option selected="selected" value="">${labelApplications}</option>
                    <c:forEach var="app" items="${apps}">
                      <option value="${app.permalink}">${app.label}</option>
                    </c:forEach>
                  </select>
                </label>
              </div>
            </c:if>

            <c:if test="${displayBookmark}">
              <c:if test="${not empty bookmarks}">
                <div class="btn-header">
                  <label class="select-header">
                    <select id="bookmarks-select" onchange="goToBookmark(this)">
                      <option selected="selected" value="">${labelBookmarks}</option>
                      <c:forEach var="bookmark" items="${bookmarks}">
                        <option value="${bookmark.url}" target="${bookmark.popup}">${bookmark.name}</option>
                      </c:forEach>
                    </select>
                  </label>
                </div>
              </c:if>
            </c:if>

          </div>
          <ul id="outils">
            <c:if test="${displayConnectedUsers}">
              <li id="connectedUsers"><a
                  href="javascript:onClick=spUserSession.viewConnectedUsers()"></a></li>
            </c:if>
            <li id="map-link-header"><a href="javascript:loadMap()" title="${labelMap}">${labelMap}</a></li>
            <c:if test="${silfn:isDefined(settings.helpURL)}">
              <li id="help-link-header"><a target="_blank" href="${settings.helpURL}" title="${labelHelp}">${labelHelp}</a></li>
            </c:if>
            <c:if test="${displayDirectory}">
              <li id="directory-link-header"><a href="javascript:changeBody('${directoryURL}')" title="${labelDirectory}">${labelDirectory}</a></li>
            </c:if>
            <c:if test="${lookHelper.backOfficeVisible}">
              <li id="adminstration-link-header"> <a
                  href="javascript:spWindow.loadAdminHomePage()"
                  title="${labelBackoffice}">${labelBackoffice}</a></li>
            </c:if>

            <c:forEach var="shortcut" items="${shortcuts}" varStatus="count">
              <c:set var="className" value="sp-link"/>
              <c:if test="${shortcut.target == '_blank'}">
                <c:set var="className" value=""/>
              </c:if>
              <li id="tools-shorcut${count.index}">
                <a class="${className}" href="${shortcut.url}" title="${shortcut.altText}" target="${shortcut.target}">
                  <c:if test="${not empty shortcut.iconURL}">
                    <img alt="${shortcut.altText}" src="${shortcut.iconURL}" />
                  </c:if>
                  <span>${shortcut.altText}</span></a>
              </li>
            </c:forEach>

          </ul>
          <div id="search-zone-header">
            <form id="search-form-header" method="get" name="searchForm">
              <div id="inputSearchSwitchable">
                <label for="query">${labelSearch}</label>
                <input id="query" size="30" name="query" placeholder="${labelSearchPlaceholder}"/>
                <viewTags:selectUsersAndGroups selectionType="USER" noUserPanel="true" noSelectionClear="true"
                                               doNotSelectAutomaticallyOnDropDownOpen="true"
                                               queryInputName="queryDirectory" id="queryDirectory"
                                               navigationalBehavior="true" onChangeJsCallback="jumpToUser"
                                               domainsFilter="${directoryDomains}" groupsFilter="${directoryGroups}" />
                <input type="hidden" value="clear" name="mode"/>
                <input type="hidden" value="${directoryDomainIds}" name="DomainIds"/>
                <input type="hidden" value="true" name="Global"/>
                <a href="#" id="searchEngineScope" class="switchSearchMode platform on" title="${labelSearchPlatform}"><span>${labelSearchPlatformShort}</span></a>
                <a href="#" id="directoryScope" class="switchSearchMode directory off" title="${labelSearchDirectory}"><span>${labelSearchDirectoryShort}</span></a>
              </div>
              <a href="javascript:searchEngine()">${labelSearchButton}</a>
            </form>
            <a id="lastResult-link-header" href="javascript:lastResultsSearchEngine()" title="${labelSearchResults}"><span>${labelSearchResults}</span></a>
            <a id="advancedSearch-link-header" href="javascript:advancedSearchEngine()" title="${labelSearchAdvanced}"><span>${labelSearchAdvanced}</span></a>
            <a id="search-help-header" href="javascript:sp.search.helpOn(this, '#query')" title="${labelSearchHelp}"><span>${labelSearchHelp}</span></a>
          </div>
        </div>
        <div id="nav" style="display: none;">
          <ul id="main-menu" class="sm ${smartmenusSkin} displayMenuAppIcons-${settings.displayMenuAppIcons}">
            <c:if test="${lookHelper.userCanDisplayMainHomePage}">
              <li class="selected" id="home">
                <a href="javascript:goToHome();"><span>${labelHome}</span></a>
              </li>
            </c:if>
            <c:forEach var="item" items="${mainItems}">
              <view:map spaceId="${item.space.id}" displayAppsFirst="${settings.displayMenuAppsFirst}"
                        displayAppIcon="${settings.displayMenuAppIcons}" megaMenu="${item.megaMenu}"
                        skipSubSpaces="${not item.dynamic}" skipComponents="${not item.dynamic}"
                        callbackJSForMainSpace="goToMainSpace" callbackJSForSubspaces="goToSpace" callbackJSForApps="goToSpaceApp"
                        forceHidingComponents="true"/>
            </c:forEach>
          </ul>
        </div>
        <div id="deco-header"> </div>
      </div>
    </div>

  </c:otherwise>
</c:choose>
