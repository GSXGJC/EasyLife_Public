package com.gsx.business.Chat.service;

import com.gsx.business.Chat.entity.MessageRecord;

import java.util.List;

public interface ChatService {
    List<MessageRecord> getMessageRecords(String userId);

    void addMessageRecord(MessageRecord messageRecord);
}
