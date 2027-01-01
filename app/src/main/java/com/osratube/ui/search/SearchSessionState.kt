package com.osratube.ui.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.osratube.core.extractor.SearchResults
import com.osratube.ui.screens.child.ChildSearchResultItem

const val MAX_CHILD_SEARCH_RESULTS = 50
const val MAX_PARENT_SEARCH_CHANNELS = 20
const val MAX_PARENT_SEARCH_VIDEOS = 50

private fun SearchResults.trimSearchResults(): SearchResults = copy(
    channels = channels.take(MAX_PARENT_SEARCH_CHANNELS),
    videos = videos.take(MAX_PARENT_SEARCH_VIDEOS),
)

class PhoneChildSearchState {
    var query by mutableStateOf("")
    var results by mutableStateOf<List<ChildSearchResultItem>>(emptyList())
    var hasSearched by mutableStateOf(false)
    var onlineSearchPerformed by mutableStateOf(false)
    var searchError by mutableStateOf(false)
    var scrollIndex by mutableIntStateOf(0)
    var scrollOffset by mutableIntStateOf(0)

    fun replaceResults(items: List<ChildSearchResultItem>) {
        results = items.take(MAX_CHILD_SEARCH_RESULTS)
    }

    fun trim(): PhoneChildSearchState {
        results = results.take(MAX_CHILD_SEARCH_RESULTS)
        return this
    }
}

class PhoneParentSearchState {
    var query by mutableStateOf("")
    var searchResults by mutableStateOf(SearchResults(emptyList(), emptyList()))
    var hasSearched by mutableStateOf(false)
    var scrollIndex by mutableIntStateOf(0)
    var scrollOffset by mutableIntStateOf(0)

    fun setResults(results: SearchResults) {
        searchResults = results.trimSearchResults()
    }

    fun trim(): PhoneParentSearchState {
        searchResults = searchResults.trimSearchResults()
        return this
    }
}
