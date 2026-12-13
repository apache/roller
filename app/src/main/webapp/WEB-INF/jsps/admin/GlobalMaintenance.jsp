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

<p class="subtitle"><s:text name="maintenance.global.subtitle" /></p>
<script type="text/javascript">
function confirmGlobalTask(action) {
    $('#messageDialog').dialog({
        width: 500,
        modal: true,
        buttons: [{ text: 'No', click: function () { $(this).dialog('close'); } },
                { text: 'Yes', click: function () { $(this).dialog('close'); $("#globalMaintenance").attr("action", "<s:url action='"+action+"' />").trigger('submit'); } }]
    });
    return false;
}
</script>

<%-- popup dialog box --%>
<div id="messageDialog" title="Message" style="display:none;">
    <div id="message"><p><s:text name="maintenance.global.confirm"/></p></div>
</div>

<s:form action="globalMaintenance" theme="bootstrap" cssClass="form-horizontal">
        <s:hidden name="salt" />
        <s:set var="run" value="getText('maintenance.button.run')" />
        <s:set var="now" value="getText('maintenance.button.now')" />
        <table class="table table-bordered">
            <tr>
                <th colspan="2"><s:text name="maintenance.global.task"/></th>
            </tr>
            <tr>
                <td>
                    <%-- Check email. --%>
                    <s:text name="maintenance.prompt.checkEmailService" />&nbsp;:&nbsp;<s:submit value="%{#now}" action="globalMaintenance!checkEmailService" />
                </td>
            </tr>
            <s:if test="getBooleanProp('search.enabled')">
                <tr>
                    <td>
                        <%-- Rebuild All Search Indexes   --%>
                        <s:text name="maintenance.prompt.indexall" />&nbsp;:&nbsp;<s:submit value="%{#now}" action="globalMaintenance!indexAll" />
                    </td>
                </tr>
            </s:if>
            <tr>
                <td>
                     <%-- Ad Hock Job --%>
                     <s:text name="maintenance.prompt.adhock" />&nbsp;:&nbsp;<s:submit value="%{#now}" onclick="confirmGlobalTask('globalMaintenance!adHockJob');return false;" />
                </td>
            </tr>
        </table>
        <br>
</s:form>