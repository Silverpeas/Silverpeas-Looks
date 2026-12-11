<%@ page pageEncoding="UTF-8" %>
<%@ page import="org.silverpeas.core.admin.user.model.UserDetail" %>
<%@ page import="org.silverpeas.core.contribution.attachment.AttachmentServiceProvider" %>
<%@ page import="org.silverpeas.core.util.URLUtil" %>
<%@ page import="org.silverpeas.web.todo.control.ToDoAccess" %>
<%@ page import="org.silverpeas.core.admin.PaginationPage" %>
<%@ page import="org.silverpeas.core.notification.user.server.channel.silvermail.SILVERMAILPersistence" %>
<%@ page import="org.silverpeas.core.notification.user.server.channel.silvermail.SilvermailCriteria.QUERY_ORDER_BY" %>
<%@ page import="java.util.List" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="view" uri="silverpeas.tags.viewGenerator" %>
<view:setBundle bundle="${sessionScope['Silverpeas_LookHelper'].localizedBundle}" var="personalBundle"/>
<%
  UserDetail user = UserDetail.getCurrentRequester();
  boolean tasks = "tasks".equals(request.getParameter("activity"));
  try {
    int defaultLimit = (Integer) request.getAttribute("personalDefaultLimit");
    String activity = request.getParameter("activity");
    if ("recent-apps".equals(activity)) {
      Integer limit = (Integer) request.getAttribute("personalActivityLimit");
      pageContext.setAttribute("links", org.silverpeas.looks.aurora.homepage.PersonalHistory
          .recentApplications(user, (String) request.getAttribute("personalAppType"), limit == null ? defaultLimit : limit));
    } else if ("recent-reads".equals(activity) || "frequent-spaces".equals(activity)) {
      Integer limit = (Integer) request.getAttribute("personalActivityLimit");
      int maximum = limit == null ? defaultLimit : limit;
      pageContext.setAttribute("links", "recent-reads".equals(activity)
          ? org.silverpeas.looks.aurora.homepage.PersonalHistory.recentReads(user, maximum)
          : org.silverpeas.looks.aurora.homepage.PersonalHistory.frequentSpaces(user, maximum));
    } else if (tasks) {
      pageContext.setAttribute("tasks", ToDoAccess.getNotCompletedToDos(user.getId()));
      pageContext.setAttribute("tasksUrl", request.getContextPath() + URLUtil.getURL(URLUtil.CMP_TODO) + "todo.jsp");
    } else if ("personal-rss".equals(request.getParameter("activity"))) {
      String source = (String) request.getAttribute("personalFeed");
      java.util.Map<String, List<org.silverpeas.components.rssaggregator.model.RSSItem>> feeds =
          (java.util.Map) request.getAttribute("personalFeedItems");
      List<org.silverpeas.components.rssaggregator.model.RSSItem> articles = new java.util.ArrayList<>();
      if (source == null) {
        for (List<org.silverpeas.components.rssaggregator.model.RSSItem> items : feeds.values()) {
          articles.addAll(items);
        }
      } else if (feeds.containsKey(source)) {
        articles = feeds.get(source);
      }
      Integer limit = (Integer) request.getAttribute("personalActivityLimit");
      int maximum = limit == null ? (source == null ? articles.size() : defaultLimit) : limit;
      pageContext.setAttribute("articles", articles.subList(0, Math.min(maximum, articles.size())));
    } else if ("notifications".equals(request.getParameter("activity"))) {
      Integer limit = (Integer) request.getAttribute("personalActivityLimit");
      pageContext.setAttribute("notifications", SILVERMAILPersistence.getMessageOfFolder(
          user.getId(), "INBOX", new PaginationPage(1, limit == null ? defaultLimit : limit), QUERY_ORDER_BY.RECEPTION_DATE_DESC));
    } else {
      pageContext.setAttribute("files", AttachmentServiceProvider.getAttachmentService()
          .listDocumentsLockedByUser(user.getId(), user.getUserPreferences().getLanguage()));
    }
  } catch (Exception ex) {
    org.silverpeas.kernel.logging.SilverLogger.getLogger(this).error(ex);
    pageContext.setAttribute("unavailable", true);
  }
%>
<c:choose>
  <c:when test="${unavailable}"><p><fmt:message bundle="${personalBundle}" key="look.personal.empty.unavailable"/></p></c:when>
  <c:when test="${param.activity == 'personal-rss'}">
    <c:choose>
      <c:when test="${empty articles}"><p><fmt:message bundle="${personalBundle}" key="look.personal.empty.rss"/></p></c:when>
      <c:otherwise><ul>
        <c:forEach items="${articles}" var="article"><li>
          <c:choose>
            <c:when test="${article.itemLink.startsWith('https://') or article.itemLink.startsWith('http://')}">
              <a class="sp-link" href="<c:out value='${article.itemLink}'/>"><c:out value="${article.itemTitle}"/></a>
            </c:when>
            <c:otherwise><c:out value="${article.itemTitle}"/></c:otherwise>
          </c:choose>
        </li></c:forEach>
      </ul></c:otherwise>
    </c:choose>
  </c:when>
  <c:when test="${param.activity == 'tasks'}">
    <c:choose>
      <c:when test="${empty tasks}"><p><fmt:message bundle="${personalBundle}" key="look.personal.empty.tasks"/></p></c:when>
      <c:otherwise><ul>
        <c:forEach items="${tasks}" var="task"><li>
          <a class="sp-link" href="<c:out value='${tasksUrl}'/>"><c:out value="${task.name}"/></a>
          (${task.percentCompleted lt 0 ? 0 : task.percentCompleted} %)
        </li></c:forEach>
      </ul></c:otherwise>
    </c:choose>
  </c:when>
  <c:when test="${param.activity == 'notifications'}">
    <c:choose>
      <c:when test="${empty notifications}"><p><fmt:message bundle="${personalBundle}" key="look.personal.empty.notifications"/></p></c:when>
      <c:otherwise><ul>
        <fmt:message bundle="${personalBundle}" key="look.personal.noSubject" var="noSubject"/>
        <c:forEach items="${notifications}" var="notification"><li>
          <c:url var="messageUrl" value="/RSILVERMAIL/jsp/ReadMessage"><c:param name="ID" value="${notification.id}"/></c:url>
          <a class="sp-link" href="<c:out value='${messageUrl}'/>"><c:out value="${empty notification.subject ? noSubject : notification.subject}"/></a>
          <fmt:formatDate value="${notification.date}" dateStyle="short"/>
        </li></c:forEach>
      </ul></c:otherwise>
    </c:choose>
  </c:when>
  <c:when test="${param.activity == 'recent-apps' or param.activity == 'recent-reads' or param.activity == 'frequent-spaces'}">
    <c:choose>
      <c:when test="${empty links}"><p><fmt:message bundle="${personalBundle}" key="look.personal.empty.${param.activity}"/></p></c:when>
      <c:otherwise><ul>
        <c:forEach items="${links}" var="link"><li>
          <a class="sp-link" href="<c:out value='${link.key}'/>"><c:out value="${link.value}"/></a>
        </li></c:forEach>
      </ul></c:otherwise>
    </c:choose>
  </c:when>
  <c:when test="${empty files}"><p><fmt:message bundle="${personalBundle}" key="look.personal.empty.files"/></p></c:when>
  <c:otherwise><ul>
    <c:forEach items="${files}" var="file"><li>
      <a class="sp-link" href="<c:out value='${file.universalURL}'/>"><c:out value="${empty file.filename ? file.title : file.filename}"/></a>
    </li></c:forEach>
  </ul></c:otherwise>
</c:choose>
