<%@ page contentType="text/html;charset=UTF-8" %><%
  request.setAttribute("auroraPersonalHomepage", Boolean.TRUE);
  request.getRequestDispatcher("/look/jsp/Main.jsp").forward(request, response);
%>
