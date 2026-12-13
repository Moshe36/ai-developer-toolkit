package com.example.library.popular;

import java.util.List;

public record PopularBooksReportedEvent(PopularBooksRange range, List<PopularBookView> rows) {
}
