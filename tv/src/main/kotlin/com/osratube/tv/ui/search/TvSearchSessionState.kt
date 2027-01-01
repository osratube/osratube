package com.osratube.tv.ui.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.osratube.core.extractor.SearchResults
import com.osratube.tv.data.TvVideoItem

const val MAX_TV_CHILD_SEARCH_RESULTS = 50
const val MAX_TV_PARENT_SEARCH_CHANNELS = 20
const val MAX_TV_PARENT_SEARCH_VIDEOS = 50

private fun SearchResults.trimSearchResults(): SearchResults = copy(
    channels = channels.take(MAX_TV_PARENT_SEARCH_CHANNELS),
    videos = videos.take(MAX_TV_PARENT_SEARCH_VIDEOS),
)

class TvChildSearchState {
    var query by mutableStateOf("")
    var results by mutableStateOf<List<TvVideoItem>>(emptyList())
    var hasSearched by mutableStateOf(false)
    var onlineSearchPerformed by mutableStateOf(false)
    var pendingFocusVideoId by mutableStateOf<String?>(null)
    var scrollIndex by mutableIntStateOf(0)
    var scrollOffset by mutableIntStateOf(0)

    fun replaceResults(items: List<TvVideoItem>) {
        results = items.take(MAX_TV_CHILD_SEARCH_RESULTS)
    }

    fun trim(): TvChildSearchState {
        results = results.take(MAX_TV_CHILD_SEARCH_RESULTS)
        return this
    }
}

class TvParentSearchState {
    var query by mutableStateOf("")
    var searchResults by mutableStateOf(SearchResults(emptyList(), emptyList()))
    var hasSearched by mutableStateOf(false)
    var pendingFocusVideoId by mutableStateOf<String?>(null)
    var scrollIndex by mutableIntStateOf(0)
    var scrollOffset by mutableIntStateOf(0)

    fun setResults(results: SearchResults) {
        searchResults = results.trimSearchResults()
    }

    fun trim(): TvParentSearchState {
        searchResults = searchResults.trimSearchResults()
        return this
    }
}
