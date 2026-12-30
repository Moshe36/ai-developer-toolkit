package com.example.library.search;

import com.example.library.constants.BookConstants;

public final class SearchPatternUtils {

    private SearchPatternUtils() {
    }

    public static String escapeLikeWildcards(String term) {
        String escape = BookConstants.SEARCH_ESCAPE;
        return term.replace(escape, escape + escape).replace("%", escape + "%").replace("_", escape + "_");
    }
}
