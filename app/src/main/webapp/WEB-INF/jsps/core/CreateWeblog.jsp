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

<p class="subtitle"><s:text name="createWebsite.prompt"/></p>

<br/>

<s:form action="createWeblog!save" theme="bootstrap" cssClass="form-horizontal validate-form">

    <s:hidden name="salt"/>

    <s:textfield label="%{getText('generic.name')}"
                 tooltip="%{getText('createWebsite.tip.name')}"
                 name="bean.name" size="30" maxlength="30" data-msg-required="%{getText('CreateWeblog.error.nameNull')}" required="required"/>

    <s:textfield label="%{getText('createWebsite.handle')}"
                 tooltip="%{getText('createWebsite.tip.handle')}"
                 name="bean.handle" size="30" maxlength="30"
                 onkeyup="handlePreview(this)" data-msg-required="%{getText('CreateWeblog.error.handleNull')}" required="required"/>

    <div class="row mb-3">
        <label class="col-sm-3"></label>
        <div class="col-sm-9 controls">
            <s:text name="createWebsite.weblogUrl" />:&nbsp;
            <s:property value="absoluteSiteURL" />/<span id="handlePreview" style="color:red">
            <s:if test="bean.handle != null">
                <s:property value="bean.handle"/>
            </s:if>
            <s:else>handle</s:else></span>
            <br>
        </div>
    </div>

    <s:textfield label="%{getText('createWebsite.emailAddress')}" cssClass="validate-email" data-msg="%{getText('CreateWeblog.error.emailAddressInvalid')}"
                 tooltip="%{getText('createWebsite.tip.email')}" data-msg-required="%{getText('CreateWeblog.error.emailAddressNull')}" required="required"
                 name="bean.emailAddress" size="40" maxlength="50"/>

    <s:select label="%{getText('createWebsite.locale')}"
              tooltip="%{getText('createWebsite.tip.locale')}"
              name="bean.locale" size="1" list="localesList" listValue="displayName"/>

    <s:select label="%{getText('createWebsite.timezone')}"
              tooltip="%{getText('createWebsite.tip.timezone')}"
              name="bean.timeZone" size="1" list="timeZonesList"/>

    <div class="row mb-3" ng-app="themeSelectModule" ng-controller="themeController">
        <label class="col-sm-3 col-form-label" for="createWeblog_bean_timeZone">
            <s:text name="createWebsite.theme" />
        </label>
        <div class="col-sm-9 controls">
            <s:select theme="simple" cssClass="form-select" name="bean.theme" size="1"
                      list="themes" listKey="id" listValue="name"
                      onchange="previewImage(this[selectedIndex].value)"/>
            <p id="themedescription"></p>
            <p><img id="themeThumbnail" src="" class="img-fluid img-thumbnail" style="max-width: 30em" /></p>

        </div>
    </div>

    <div class="row mb-3">
        <div class="col-sm-9 offset-sm-3">
            <s:submit cssClass="btn btn-primary"
              value="%{getText('createWebsite.button.save')}" theme="simple"/>
            <input class="btn btn-outline-secondary" type="button" value="<s:text name="generic.cancel"/>"
                   onclick="window.location='<s:url action="menu"/>'"/>
        </div>
    </div>

</s:form>

<%-- ============================================================================== --%>

<script>

    document.forms[0].elements[0].focus();

    var saveButton;

    $( document ).ready(function() {

        jQuery("form.validate-form").validate();
        // Added method to check valid email address and add a custom error message
        jQuery.validator.addMethod(
            "regex",
            function(value, element, regexp)  {
                if (regexp && regexp.constructor != RegExp) {
                    regexp = new RegExp(regexp);
                } else if (regexp.global) {
                    regexp.lastIndex = 0;
                }
                return this.optional(element) || regexp.test(value);
            }
        );
        // Applied email rules to field with class name validate-email
        jQuery( ".validate-email" ).rules( "add", {
            minlength: 3,
            maxlength: 255,
            email: true,
            regex: /^\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,4}\b$/i
        });

        saveButton = $("#createWeblog_0");

        previewImage($('select[name="bean.theme"]').val());

    });

    function handlePreview(handle) {
        previewSpan = document.getElementById("handlePreview");
        var n1 = previewSpan.childNodes[0];
        var n2 = document.createTextNode(handle.value);
        if (handle.value == null) {
            previewSpan.appendChild(n2);
        } else {
            previewSpan.replaceChild(n2, n1);
        }
    }

    function previewImage(themeId) {
        $.ajax({ url: "<s:property value='siteURL' escapeHtml="false" escapeJavaScript="true" />/roller-ui/authoring/themedata",
            data: {theme:themeId}, success: function(data) {
                $('#themedescription').text(data.description);
                if (data.previewPath) {
                    $('#themeThumbnail').attr('src','<s:property value="siteURL" escapeHtml="false" escapeJavaScript="true" />' + data.previewPath).show();
                } else {
                    $('#themeThumbnail').removeAttr('src').hide();
                }
            }
        });
    }

</script>
