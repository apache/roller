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

package org.apache.roller.weblogger.pojos.wrapper;

import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.text.StringEscapeUtils;
import org.apache.roller.weblogger.WebloggerException;
import org.apache.roller.weblogger.business.URLStrategy;
import org.apache.roller.weblogger.pojos.WeblogCategory;
import org.apache.roller.weblogger.util.CommentAuthorUrl;


/**
 * Pojo safety wrapper for WeblogCategory objects.
 */
public final class WeblogCategoryWrapper {
    
    // keep a reference to the wrapped pojo
    private final WeblogCategory pojo;
    
    // url strategy to use for any url building
    private final URLStrategy urlStrategy;
    
    
    // this is private so that we can force the use of the .wrap(pojo) method
    private WeblogCategoryWrapper(WeblogCategory toWrap, URLStrategy strat) {
        this.pojo = toWrap;
        this.urlStrategy = strat;
    }
    
    
    // wrap the given pojo if it is not null
    public static WeblogCategoryWrapper wrap(WeblogCategory toWrap, URLStrategy strat) {
        if (toWrap != null) {
            return new WeblogCategoryWrapper(toWrap, strat);
        }
        
        return null;
    }
    
    
    public String getId() {
        return this.pojo.getId();
    }
    
    
    public String getName() {
        return this.pojo.getName();
    }
    
    
    /**
     * The description as HTML-escaped text. It is stored as plain text, and
     * the themes print it into the page as it is.
     */
    public String getDescription() {
        return StringEscapeUtils.escapeHtml4(this.pojo.getDescription());
    }
    
    
    /**
     * The image URL when it is an http or https URL, otherwise null. Checked
     * again here in case it was stored before the current rules.
     */
    public String getImage() {
        return CommentAuthorUrl.normalize(this.pojo.getImage());
    }

    public WeblogWrapper getWebsite() {
        return WeblogWrapper.wrap(this.pojo.getWeblog(), urlStrategy);
    }

    /**
     * The category's published entries. Templates never see drafts, pending
     * or scheduled entries, so the argument is kept only for compatibility.
     */
    public List<WeblogEntryWrapper> retrieveWeblogEntries(boolean publishedOnly) throws WebloggerException {
        return this.pojo.retrieveWeblogEntries(true).stream()
                .map(entry -> WeblogEntryWrapper.wrap(entry, urlStrategy))
                .collect(Collectors.toList());
    }
    
    
    public boolean isInUse() {
        return this.pojo.isInUse();
    }
    
}
