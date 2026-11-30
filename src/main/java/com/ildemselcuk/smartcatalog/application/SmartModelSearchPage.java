package com.ildemselcuk.smartcatalog.application;

import java.util.List;

import com.ildemselcuk.smartcatalog.domain.SmartModel;

public record SmartModelSearchPage(List<SmartModel> models, String nextPageToken) {
}
