<%@ page pageEncoding="UTF-8" %>
<%@ page import="org.silverpeas.core.admin.user.model.User" %>
<%@ page import="org.silverpeas.kernel.bundle.ResourceLocator" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%
  User visitor = (User) request.getAttribute("auroraWidgetViewer");
  if (visitor == null) {
    visitor = User.getCurrentRequester();
  }
  if (visitor != null && !visitor.isAnonymous() && visitor.getFirstName() != null) {
    pageContext.setAttribute("welcomeFirstName", visitor.getFirstName().strip());
  }
  java.util.Map<?, ?> settings = (java.util.Map<?, ?>) request.getAttribute("auroraWidgetSettings");
  if (settings != null && settings.get("message") instanceof String && !((String) settings.get("message")).isEmpty()) {
    pageContext.setAttribute("welcomeLines", ((String) settings.get("message")).split("\\R", -1));
  }
  java.time.ZoneId zone = visitor == null || visitor.isAnonymous() ? java.time.ZoneId.systemDefault()
      : visitor.getUserPreferences().getZoneId();
  int hour = java.time.LocalTime.now(zone).getHour();
  org.silverpeas.kernel.bundle.SettingBundle homepageSettings = ResourceLocator.getSettingBundle("org.silverpeas.looks.aurora.settings.homepage");
  boolean daytime = hour >= homepageSettings.getInteger("welcome.dayStartHour", 6)
      && hour < homepageSettings.getInteger("welcome.eveningStartHour", 18);
  String language = (String) request.getAttribute("homepageLanguage");
  pageContext.setAttribute("welcomeGreeting", ResourceLocator.getLocalizationBundle(
      "org.silverpeas.looks.aurora.multilang.lookBundle", language).getString(
          daytime ? "look.home.welcome.greeting" : "look.home.welcome.evening"));
%>
<h4><c:out value="${welcomeGreeting}"/><c:if test="${not empty welcomeFirstName}"> <c:out value="${welcomeFirstName}"/></c:if></h4>
<c:if test="${not empty welcomeLines}">
  <p><c:forEach items="${welcomeLines}" var="line" varStatus="status"><c:if test="${not status.first}"><br></c:if><c:out value="${line}"/></c:forEach></p>
</c:if>
