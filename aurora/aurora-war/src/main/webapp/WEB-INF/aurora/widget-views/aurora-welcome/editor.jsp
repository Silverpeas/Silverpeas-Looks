<%@ page pageEncoding="UTF-8" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<label for="welcome-message"><c:out value="${requestScope.auroraWidgetFields.message}"/></label>
<textarea id="welcome-message" name="setting.message" rows="4" maxlength="2000"><c:out value="${requestScope.auroraWidgetSettings.message}"/></textarea>
