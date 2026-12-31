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

import java.io.File;
import java.io.FileInputStream;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.roller.weblogger.util.MediaTypePolicy;
import org.apache.roller.weblogger.WebloggerException;
import org.apache.roller.weblogger.business.FileIOException;
import org.apache.roller.weblogger.business.MediaFileManager;
import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.config.WebloggerRuntimeConfig;
import org.apache.roller.weblogger.pojos.MediaFile;
import org.apache.roller.weblogger.pojos.MediaFileDirectory;
import org.apache.struts2.action.UploadedFilesAware;
import org.apache.roller.weblogger.ui.core.RollerContext;
import org.apache.roller.weblogger.util.RollerMessages;
import org.apache.roller.weblogger.util.URLUtilities;
import org.apache.struts2.convention.annotation.AllowedMethods;
import org.apache.struts2.dispatcher.multipart.UploadedFile;
import org.apache.struts2.interceptor.parameter.StrutsParameter;
import org.apache.struts2.interceptor.validation.SkipValidation;

import java.util.List;

/**
 * The media file details page: a preview, facts and actions for one file,
 * and a form to edit its metadata. It links back to the library page the
 * user came from, which the library passes as returnQuery.
 */
@SuppressWarnings("serial")
// TODO: make this work @AllowedMethods({"execute","save"})
public class MediaFileEdit extends MediaFileBase implements UploadedFilesAware {

    private static Log log = LogFactory.getLog(MediaFileEdit.class);
    private MediaFileBean bean = new MediaFileBean();
    private MediaFileDirectory directory;

    // replacement file uploaded by the user, if applicable, injected
    // by the actionFileUpload interceptor
    private UploadedFile uploadedFile = null;

    // the file shown, as stored; the form edits a copy in the bean
    private MediaFile mediaFile = null;

    // library query string (MediaFileView.getLibraryQuery()) to return to
    private String returnQuery = null;

    public MediaFileEdit() {
        this.actionName = "mediaFileEdit";
        this.desiredMenu = "editor";
        this.pageTitle = "mediaFileEdit.title";
    }

    /**
     * Prepares edit action.
     */
    @Override
    public void myPrepare() {
        refreshAllDirectories();
        try {
            MediaFileManager mgr = WebloggerFactory.getWeblogger().getMediaFileManager();
            // The directory always comes from the weblog, by id.
            directory = null;
            if (!StringUtils.isEmpty(bean.getDirectoryId())) {
                setDirectory(mgr.getMediaFileDirectory(getActionWeblog(), bean.getDirectoryId()));
            }
            // Loaded here, not only in execute() and save(): when field
            // validation fails, Struts returns INPUT without calling save(),
            // and the page still needs the file to show the form again.
            if (!StringUtils.isEmpty(getMediaFileId())) {
                this.mediaFile = mgr.getMediaFile(getActionWeblog(), getMediaFileId());
            }
        } catch (WebloggerException ex) {
            log.error("Error looking up media file or directory", ex);
        }

    }

    @Override
    public void withUploadedFiles(List<UploadedFile> uploadedFiles) {
        this.uploadedFile = uploadedFiles.isEmpty() ? null : uploadedFiles.get(0);
    }

    /**
     * Validates media file metadata to be updated.
     */
    public void myValidate() {
        MediaFile fileWithSameName = getDirectory().getMediaFile(getBean().getName());
        if (fileWithSameName != null && !fileWithSameName.getId().equals(getMediaFileId())) {
            addError("MediaFile.error.duplicateName", getBean().getName());
        }
    }

    /**
     * Show form for adding a new media file.
     * 
     * @return String The result of the action.
     */
    @SkipValidation
    @Override
    public String execute() {
        MediaFileManager manager = WebloggerFactory.getWeblogger().getMediaFileManager();
        try {
            this.mediaFile = manager.getMediaFile(getActionWeblog(), getMediaFileId());
            if (this.mediaFile == null) {
                addError("MediaFile.error.view");
                return INPUT;
            }
            this.bean.copyFrom(this.mediaFile);

        } catch (FileIOException ex) {
            addError("uploadFiles.error.upload", bean.getName());

        } catch (Exception e) {
            log.error("Error uploading file " + bean.getName(), e);
            addError("uploadFiles.error.upload", bean.getName());
        }

        return INPUT;
    }

    /**
     * Save a media file.
     * 
     * @return String The result of the action.
     */
    public String save() {
        if (this.mediaFile == null) {
            try {
                this.mediaFile = WebloggerFactory.getWeblogger().getMediaFileManager()
                        .getMediaFile(getActionWeblog(), getMediaFileId());
            } catch (WebloggerException ex) {
                log.error("Error looking up media file " + getMediaFileId(), ex);
            }
        }
        if (this.mediaFile == null) {
            addError("MediaFile.error.view");
            return INPUT;
        }
        myValidate();
        if (!hasActionErrors()) {
            MediaFileManager manager = WebloggerFactory.getWeblogger().getMediaFileManager();
            try {
                MediaFile mediaFile = manager.getMediaFile(getActionWeblog(), getMediaFileId());
                this.mediaFile = mediaFile;
                boolean moving = getBean().getDirectoryId() != null
                        && !getBean().getDirectoryId().equals(mediaFile.getDirectory().getId());
                boolean renaming = getBean().getName() != null
                        && !getBean().getName().equals(mediaFile.getName());
                if ((uploadedFile != null || moving || renaming) && !mayChange(mediaFile)) {
                    addError("mediaFile.themeFileAdminOnly", mediaFile.getName());
                    return INPUT;
                }
                if (renaming && !mayRename(mediaFile)) {
                    return INPUT;
                }
                boolean originalPathEditable = getBooleanProp("mediafile.originalPathEdit.enabled");
                if (originalPathEditable
                        && !mayChangeOriginalPath(mediaFile, getBean().getOriginalPath())) {
                    addError("mediaFile.originalPathAdminOnly", mediaFile.getName());
                    return INPUT;
                }
                bean.copyTo(mediaFile);
                if (originalPathEditable) {
                    mediaFile.setOriginalPath(bean.getOriginalPath());
                }

                if (uploadedFile != null
                        && uploadedFile.getContent() instanceof File uploadFile) {
                    mediaFile.setLength(uploadFile.length());
                    String declaredType = MediaTypePolicy.normalizeType(
                            uploadedFile.getContentType());
                    RollerMessages errors = new RollerMessages();
                    if (!WebloggerFactory.getWeblogger().getFileContentManager().canSave(
                            getActionWeblog(), uploadedFile.getOriginalName(), declaredType,
                            uploadFile.length(), errors)) {
                        throw new FileIOException(errors.toString());
                    }
                    // Replacing the body re-decides the type, on the same
                    // terms as the original upload.
                    mediaFile.setContentType(MediaTypePolicy.storedTypeFor(
                            uploadedFile.getOriginalName(), declaredType,
                            RollerContext.getServletContext()::getMimeType));
                    manager.updateMediaFile(getActionWeblog(), mediaFile,
                            new FileInputStream(uploadFile));
                } else {
                    manager.updateMediaFile(getActionWeblog(), mediaFile);
                }

                // Move file
                if (!getBean().getDirectoryId().equals(
                        mediaFile.getDirectory().getId())) {
                    log.debug("Processing move of " + mediaFile.getId());
                    setSelectedMediaFiles(new String[] { mediaFile.getId() });
                    setSelectedDirectory(getBean().getDirectoryId());
                    doMoveSelected();
                }

                WebloggerFactory.getWeblogger().flush();

                addMessage("mediaFile.update.success");
                this.mediaFile = manager.getMediaFile(getActionWeblog(), getMediaFileId());
                this.bean.copyFrom(this.mediaFile);
                return SUCCESS;

            } catch (FileIOException ex) {
                addError("uploadFiles.error.upload", bean.getName());

            } catch (Exception e) {
                log.error("Error uploading file " + bean.getName(), e);
                addError("uploadFiles.error.upload", bean.getName());
            }

        }
        return INPUT;
    }

    /**
     * A new name follows the same type rules as an upload. Adds an error when
     * they refuse it.
     */
    private boolean mayRename(MediaFile mediaFile) {
        String type = MediaTypePolicy.normalizeType(uploadedFile != null
                ? uploadedFile.getContentType() : mediaFile.getContentType());
        if (type == null) {
            // older files may have no usable type; the name still counts
            type = MediaTypePolicy.DEFAULT_TYPE;
        }
        if (!WebloggerFactory.getWeblogger().getFileContentManager()
                .isTypeAllowed(getBean().getName(), type)) {
            addError("error.upload.forbiddenFile", List.of(getBean().getName(), type));
            return false;
        }
        return true;
    }

    public MediaFile getMediaFile() {
        return mediaFile;
    }

    public String getReturnQuery() {
        return returnQuery;
    }

    /**
     * The library page to return to. Only the query string comes from the
     * request, and only URL-safe characters are kept. getLibraryURL() sets
     * the weblog itself, so the link always points at this weblog's library.
     */
    @StrutsParameter
    public void setReturnQuery(String returnQuery) {
        this.returnQuery = returnQuery != null && returnQuery.length() <= 2000
                && returnQuery.matches("[A-Za-z0-9._~%&=+*-]*") ? returnQuery : null;
    }

    public String getLibraryURL() {
        StringBuilder query = new StringBuilder("weblog=")
                .append(URLUtilities.encode(getActionWeblog().getHandle()));
        if (StringUtils.isNotEmpty(returnQuery)) {
            // any weblog in the returned query is dropped; this one is used
            for (String param : StringUtils.split(returnQuery, '&')) {
                if (!param.equals("weblog") && !param.startsWith("weblog=")) {
                    query.append('&').append(param);
                }
            }
        } else if (mediaFile != null) {
            query.append("&directoryId=").append(URLUtilities.encode(mediaFile.getDirectory().getId()));
        }
        return WebloggerRuntimeConfig.getRelativeContextURL()
                + "/roller-ui/authoring/mediaFileView.rol?" + query;
    }

    @StrutsParameter(depth = 1)
    public MediaFileBean getBean() {
        return bean;
    }

    public void setBean(MediaFileBean b) {
        this.bean = b;
    }

    public MediaFileDirectory getDirectory() {
        return directory;
    }

    // package-private: set by the action only, never bound from a request
    void setDirectory(MediaFileDirectory directory) {
        this.directory = directory;
    }

}
