<%--
  Licensed to the Apache Software Foundation (ASF) under one
  or more contributor license agreements.  See the NOTICE file
  distributed with this work for additional information
  regarding copyright ownership.  The ASF licenses this file
  to you under the Apache License, Version 2.0 (the
  "License"); you may not use this file except in compliance
  with the License.  You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing,
  software distributed under the License is distributed on an
  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
  KIND, either express or implied.  See the License for the
  specific language governing permissions and limitations
  under the License.
--%>
<%@ include file="/WEB-INF/jsps/taglibs-struts2.jsp" %>
<script>
    $(document).ready(function () {
        <%-- Stop removing messages here. true clears queued animations, and false stops the element at its current height --%>
        $(".alert").stop(true, false);
    });
</script>
<p class="subtitle"><s:text name="maintenance.global.subtitle" /></p>

<s:form action="globalMaintenance" theme="bootstrap" cssClass="form-horizontal">
        <s:hidden name="salt" />
        <s:set var="now" value="getText('maintenance.button.now')" />
        <table class="table table-bordered">
            <tr>
                <th colspan="2"><s:text name="maintenance.global.task"/></th>
            </tr>
            <tr>
                <td>
                    <%-- Check email. --%>
                    <s:text name="maintenance.prompt.checkEmailService" />&nbsp;:<s:submit value="%{#now}" action="globalMaintenance!checkEmailService" />
                </td>
            </tr>
            <s:if test="getBooleanProp('search.enabled')">
                <tr>
                    <td>
                        <%-- Rebuild All Search Indexes   --%>
                        <s:text name="maintenance.prompt.indexall" />&nbsp;:<s:submit value="%{#now}" action="globalMaintenance!indexAll" />
                    </td>
                </tr>
            </s:if>
        </table>
        <br>
</s:form>