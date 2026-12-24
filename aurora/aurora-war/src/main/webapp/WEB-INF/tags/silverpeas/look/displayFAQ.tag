<%--
  ~ Copyright (C) 2000 - 2026 Silverpeas
  ~
  ~ This program is free software: you can redistribute it and/or modify
  ~ it under the terms of the GNU Affero General Public License as
  ~ published by the Free Software Foundation, either version 3 of the
  ~ License, or (at your option) any later version.
  ~
  ~ As a special exception to the terms and conditions of version 3.0 of
  ~ the GPL, you may redistribute this Program in connection with Free/Libre
  ~ Open Source Software ("FLOSS") applications as described in Silverpeas's
  ~ FLOSS exception.  You should have received a copy of the text describing
  ~ the FLOSS exception, and it is also available here:
  ~ "https://www.silverpeas.org/legal/floss_exception.html"
  ~
  ~ This program is distributed in the hope that it will be useful,
  ~ but WITHOUT ANY WARRANTY; without even the implied warranty of
  ~ MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
  ~ GNU Affero General Public License for more details.
  ~
  ~ You should have received a copy of the GNU Affero General Public License
  ~ along with this program.  If not, see <https://www.gnu.org/licenses/>.
  --%>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="silverpeas.tags.silverFunctions" prefix="silfn" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>

<c:set var="lookHelper" value="${sessionScope['Silverpeas_LookHelper']}"/>
<view:setBundle bundle="${lookHelper.localizedBundle}"/>

<%@ attribute name="hideTitle" required="false" type="java.lang.Boolean" %>
<%@ attribute name="questions"
              required="true"
              type="org.silverpeas.looks.aurora.Questions" %>

<%@ attribute name="id" type="java.lang.String" required="false" %>
<%@ attribute name="title" type="java.lang.String" required="false" %>
<fmt:message var="labelQuestions" key="look.home.faq.title"/>
<fmt:message var="labelQuestionsPost" key="look.home.faq.post"/>
<fmt:message var="labelQuestionsMore" key="look.home.faq.more"/>

<c:if test="${not empty questions.list}">
  <div class="secteur-container homepage-faq faq" id="${empty id ? 'faq-home' : id}">
    <c:if test="${not hideTitle}"><h4><c:out value="${empty title ? labelQuestions : title}"/></h4></c:if>
    <ul class="homepage-faq-questions" role="list">
      <c:forEach var="question" items="${questions.list}" varStatus="status">
        <c:url var="questionURL" value="${question.permalink}"/>
        <li>
          <a class="sp-permalink homepage-faq-question" href="<c:out value='${questionURL}'/>">
            <c:if test="${status.first}">
              <img src="/weblib/skins/waves/imgDesign/deco-faq.png" alt=""
                   class="homepage-faq-illustration" width="56" height="50"/>
            </c:if>
            <span class="homepage-faq-question-title"><c:out value="${question.title}"/></span>
            <span class="homepage-faq-chevron" aria-hidden="true"></span>
          </a>
        </li>
      </c:forEach>
    </ul>
    <div class="homepage-faq-actions">
      <a class="homepage-faq-action homepage-faq-all" href="${questions.appURL}"><c:out value="${labelQuestionsMore}"/></a>
      <c:if test="${questions.canAskAQuestion}">
        <c:url var="newQuestionURL" value="${questions.requestURL}"/>
        <a class="homepage-faq-action" href="${newQuestionURL}"><c:out value="${labelQuestionsPost}"/></a>
      </c:if>
    </div>
  </div>
</c:if>