/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.roller.weblogger.ui.struts2.admin;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Collections;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.roller.weblogger.WebloggerException;
import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.business.search.IndexManager;
import org.apache.roller.weblogger.config.WebloggerRuntimeConfig;
import org.apache.roller.weblogger.pojos.GlobalPermission;
import org.apache.roller.weblogger.ui.struts2.util.UIAction;
import org.apache.roller.weblogger.util.MailUtil;

import io.micrometer.common.util.StringUtils;
import jakarta.mail.MessagingException;

/**
 * Allows Administrator to perform global maintenance operations
 */
public class GlobalMaintenance extends UIAction {

    private static final long serialVersionUID = -7761493347453418717L;
    private static Log log = LogFactory.getLog(GlobalMaintenance.class);

    public GlobalMaintenance() {
        this.actionName = "globalMaintenance";
        this.desiredMenu = "admin";
        this.pageTitle = "maintenance.global.title";
    }

    @Override
    public boolean isWeblogRequired() {
        return false;
    }

    @Override
    public List<String> requiredGlobalPermissionActions() {
        return Collections.singletonList(GlobalPermission.ADMIN);
    }

    public String execute() {
        return SUCCESS;
    }

    /**
     * Rebuild all search indexes.
     */
    public String indexAll() {

        try {

            // Index
            IndexManager indexManager = WebloggerFactory.getWeblogger().getIndexManager();

            // Rebuild search indexes
            indexManager.rebuildWeblogIndex();

            // Trigger a cache invalidation, required but invalidates salt
            // CacheManager.clear();

            addMessage("maintenance.message.indexedall");

        } catch (Exception e) {
            log.error("Error doing index rebuild all", e);
            addError("error.unexpected");
        }

        return SUCCESS;
    }

    /**
     * Check email service.
     *
     * @return the status
     */
    public String checkEmailService() {

        try {

            if (MailUtil.isMailConfigured()) {

                String subject = "Action - GlobalMaintenance.checkEmailService()";
                String content = "Just a test email to Sysadmin using MailUtil.sendTextMessage(..) to : "
                        + WebloggerRuntimeConfig.getProperty("site.adminemail") + ".";

                String to = WebloggerRuntimeConfig.getProperty("site.adminemail");
                String from = WebloggerRuntimeConfig.getProperty("site.adminemail");

                if (StringUtils.isNotEmpty(from) && StringUtils.isNotEmpty(to)) {

                    MailUtil.sendTextMessage(from, new String[] { to }, null /* cc */, null/* bcc */, subject, content);

                    addActionMessage("Success sending Sysadmin Email using MailUtil.sendTextMessage(..)");

                } else {

                    String msg = "ERROR: Problem sending sysadmin email. Recipients, to: " + to + " from : " + from;
                    log.error(msg);
                    addActionError(msg);
                }

            } else {

                addActionError("Email is not configured. See logs for more details.");
            }

        } catch (MessagingException me) {

            // As we might be on a remote server show stack trace
            String msg = "Error sending Sysadmin Email using MailUtil.sendTextMessage(..) : ";

            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.print(" [ ");
            pw.print(me.getClass().getName());
            pw.print(" ] ");
            me.printStackTrace(pw);
            msg += sw.toString();

            log.error(msg);
            addActionError(msg);

        }

        if (hasActionErrors()) {
            addActionError("Problem connecting to email provider, email service not available.");
        }

        return SUCCESS;
    }

    /**
     * Ad hock job.
     * 
     * @return the string
     * @throws WebloggerException
     */
    public String adHockJob() throws WebloggerException {

        try {

            // Use this to fix any data changes that would be difficult to do via sql.

            addMessage("maintenance.global.completednormally");

        } catch (Exception e) {
            log.error("Error running adhock job", e);
            addError("error.unexpected");

        } finally {

            // Flush for operation
            WebloggerFactory.getWeblogger().flush();
        }

        // noop
        addMessage("maintenance.message.adhock");

        return SUCCESS;
    }
}
