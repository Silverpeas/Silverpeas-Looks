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
  String language = (String) request.getAttribute("homepageLanguage");
  pageContext.setAttribute("welcomeGreeting", ResourceLocator.getLocalizationBundle(
      "org.silverpeas.looks.aurora.multilang.lookBundle", language).getString("look.home.welcome.greeting"));
%>
<p><strong><c:out value="${welcomeGreeting}"/><c:if test="${not empty welcomeFirstName}"> <c:out value="${welcomeFirstName}"/></c:if></strong></p>
<c:if test="${not empty welcomeLines}">
  <p><c:forEach items="${welcomeLines}" var="line" varStatus="status"><c:if test="${not status.first}"><br></c:if><c:out value="${line}"/></c:forEach></p>
</c:if>
