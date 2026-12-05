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

package org.apache.roller.weblogger.ui.struts2.editor;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.roller.weblogger.WebloggerException;
import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.business.WeblogEntryManager;
import org.apache.roller.weblogger.business.search.IndexManager;
import org.apache.roller.weblogger.pojos.WeblogEntry;
import org.apache.roller.weblogger.pojos.WeblogPermission;
import org.apache.roller.weblogger.ui.struts2.util.UIAction;
import org.apache.roller.weblogger.util.cache.CacheManager;
import org.apache.struts2.convention.annotation.AllowedMethods;
import org.apache.struts2.interceptor.parameter.StrutsParameter;

import java.util.Collections;
import java.util.List;

/**
 * Remove a weblog entry.
 */
// TODO: make this work @AllowedMethods({"execute","remove"})
public class EntryRemove extends UIAction {

    private static Log log = LogFactory.getLog(EntryRemove.class);

    /** Result for a member who cannot see the entries list. */
    static final String SUCCESS_EDITOR = "success-editor";

    // id of entry to remove
    private String removeId = null;

    // entry object to remove
    private WeblogEntry removeEntry = null;

    public EntryRemove() {
        // actionName defined in struts.xml as it's different based on the caller
        this.desiredMenu = "editor";
        this.pageTitle = "weblogEdit.deleteEntry";
    }

    @Override
    public void myPrepare() {
        // The entry always comes from the weblog, by id.
        removeEntry = null;
        if (getRemoveId() != null) {
            try {
                WeblogEntryManager wmgr = WebloggerFactory.getWeblogger()
                        .getWeblogEntryManager();
                setRemoveEntry(wmgr.getWeblogEntry(getActionWeblog(), getRemoveId()));
            } catch (WebloggerException ex) {
                log.error("Error looking up entry by id - " + getRemoveId(), ex);
            }
        }
    }

    @Override
    public String execute() {
        if (!canRemoveEntry()) {
            return DENIED;
        }
        return INPUT;
    }

    public String remove() {

        if (!canRemoveEntry()) {
            return DENIED;
        }

        if (getRemoveEntry() != null) {
            try {
                WeblogEntry entry = getRemoveEntry();
                IndexManager manager = WebloggerFactory.getWeblogger().getIndexManager();

                // remove from search index
                try {
                    manager.removeEntryIndexOperation(entry);
                } catch (WebloggerException ex) {
                    log.warn("Trouble removing entry from search index", ex);
                }

                // flush caches
                CacheManager.invalidate(entry);

                // remove entry itself
                WeblogEntryManager wmgr = WebloggerFactory.getWeblogger()
                        .getWeblogEntryManager();
                wmgr.removeWeblogEntry(entry);
                WebloggerFactory.getWeblogger().flush();

                // note to user
                addMessage("weblogEdit.entryRemoved", entry.getTitle());

                return canListEntries() ? SUCCESS : SUCCESS_EDITOR;

            } catch (Exception e) {
                log.error("Error removing entry " + getRemoveId(), e);
                addError("generic.error.check.logs");
            }
        } else {
            addError("weblogEntry.notFound");
            return ERROR;
        }

        return INPUT;
    }

    /**
     * The entries list needs the Author role, so a Limited member returns to
     * the editor after a removal instead. The entry is already gone when this
     * runs, so a failed lookup falls back to the editor rather than an error.
     */
    private boolean canListEntries() {
        WeblogPermission listPerm = new WeblogPermission(getActionWeblog(),
                Collections.singletonList(WeblogPermission.POST));
        try {
            return WebloggerFactory.getWeblogger().getUserManager()
                    .checkPermission(listPerm, getAuthenticatedUser());
        } catch (WebloggerException ex) {
            log.warn("Error checking permissions after removing entry " + getRemoveId(), ex);
            return false;
        }
    }

    private boolean canRemoveEntry() {
        if (getRemoveEntry() == null) {
            return true;
        }
        try {
            return getRemoveEntry().hasWritePermissions(getAuthenticatedUser());
        } catch (WebloggerException ex) {
            log.error("Error checking permissions on entry " + getRemoveId(), ex);
            return false;
        }
    }

    public String getRemoveId() {
        return removeId;
    }

    @StrutsParameter
    public void setRemoveId(String removeId) {
        this.removeId = removeId;
    }

    public WeblogEntry getRemoveEntry() {
        return removeEntry;
    }

    // package-private: set by the action only, never bound from a request
    void setRemoveEntry(WeblogEntry removeEntry) {
        this.removeEntry = removeEntry;
    }

    // lets LIMITED users in; canRemoveEntry() limits them to draft/pending entries
    @Override
    public List<String> requiredWeblogPermissionActions() {
        return Collections.singletonList(WeblogPermission.EDIT_DRAFT);
    }

}
