package com.example.library.popular;

import java.util.List;

import com.example.library.constants.BookConstants;
import com.example.library.domain.Book;
import com.example.library.lending.Processor;
import com.example.library.repository.BookRepository;
import com.example.library.service.AbstractBaseEntityServiceImpl;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PopularBooksServiceImpl extends AbstractBaseEntityServiceImpl<Book, Long>
        implements PopularBooksService {

    private final PopularBooksRangeResolver rangeResolver;
    private final Processor<PopularBooksCommand, List<PopularBookView>> processor;
    private final ApplicationEventPublisher events;

    public PopularBooksServiceImpl(BookRepository repository, PopularBooksRangeResolver rangeResolver,
            Processor<PopularBooksCommand, List<PopularBookView>> processor, ApplicationEventPublisher events) {
        super(repository, BookConstants.ENTITY_NAME);
        this.rangeResolver = rangeResolver;
        this.processor = processor;
        this.events = events;
    }

    @Override
    @PopularBooksReportTimed
    public List<PopularBookView> report(PopularBooksQuery query) {
        PopularBooksRange range = rangeResolver.resolve(query);
        List<PopularBookView> rows = processor.process(new PopularBooksCommand(range));
        events.publishEvent(new PopularBooksReportedEvent(range, rows));
        return rows;
    }
}
