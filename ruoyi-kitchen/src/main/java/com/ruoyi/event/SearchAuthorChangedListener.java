package com.ruoyi.event;

import com.ruoyi.enums.search.SearchAggregateType;
import com.ruoyi.service.ISearchIndexOutboxService;
import com.ruoyi.system.event.SysUserChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class SearchAuthorChangedListener
{
    private final ISearchIndexOutboxService outboxService;

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    public void onUserChanged(SysUserChangedEvent event)
    {
        outboxService.enqueue(SearchAggregateType.AUTHOR, event.userId());
    }
}
