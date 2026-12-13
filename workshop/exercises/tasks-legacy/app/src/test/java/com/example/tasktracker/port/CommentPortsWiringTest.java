package com.example.tasktracker.port;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.tasktracker.adapter.out.JpaCommentStoreAdapter;
import com.example.tasktracker.adapter.out.MemberServiceCommentAuthorAdapter;
import com.example.tasktracker.adapter.out.SpringCommentEventAdapter;
import com.example.tasktracker.adapter.out.TaskRepositoryCommentTaskAdapter;
import com.example.tasktracker.port.in.AddCommentService;
import com.example.tasktracker.port.in.AddCommentUseCase;
import com.example.tasktracker.port.in.ListCommentsService;
import com.example.tasktracker.port.in.ListCommentsUseCase;
import com.example.tasktracker.port.out.CommentAuthorPort;
import com.example.tasktracker.port.out.CommentEventPort;
import com.example.tasktracker.port.out.CommentStorePort;
import com.example.tasktracker.port.out.CommentTaskPort;
import com.example.tasktracker.web.CommentGateway;
import com.example.tasktracker.web.SwitchingCommentGateway;

@SpringBootTest
class CommentPortsWiringTest {

    @Autowired
    private AddCommentUseCase addUseCase;
    @Autowired
    private ListCommentsUseCase listUseCase;
    @Autowired
    private CommentTaskPort taskPort;
    @Autowired
    private CommentAuthorPort authorPort;
    @Autowired
    private CommentStorePort storePort;
    @Autowired
    private CommentEventPort eventPort;
    @Autowired
    private CommentGateway gateway;

    @Test
    void portsResolveToTheirAdapters() {
        assertThat(addUseCase).isInstanceOf(AddCommentService.class);
        assertThat(listUseCase).isInstanceOf(ListCommentsService.class);
        assertThat(taskPort).isInstanceOf(TaskRepositoryCommentTaskAdapter.class);
        assertThat(authorPort).isInstanceOf(MemberServiceCommentAuthorAdapter.class);
        assertThat(storePort).isInstanceOf(JpaCommentStoreAdapter.class);
        assertThat(eventPort).isInstanceOf(SpringCommentEventAdapter.class);
        assertThat(gateway).isInstanceOf(SwitchingCommentGateway.class);
    }
}
