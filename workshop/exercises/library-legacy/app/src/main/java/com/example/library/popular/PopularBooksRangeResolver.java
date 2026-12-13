package com.example.library.popular;

/** Strategy turning the optional dates of a request into the range to report on. */
public interface PopularBooksRangeResolver {

    PopularBooksRange resolve(PopularBooksQuery query);
}
