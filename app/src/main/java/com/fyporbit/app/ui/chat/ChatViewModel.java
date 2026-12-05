package com.fyporbit.app.ui.chat;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.concurrent.AppExecutors;
import com.fyporbit.app.core.concurrent.ChatOutbox;
import com.fyporbit.app.data.model.ChatMessage;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.CommunicationRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Group chat. Sending uses the ChatOutbox producer–consumer (wait/notifyAll):
 * UI thread → (thread pool) enqueue → "chat-outbox" thread delivers in order, retrying offline.
 * LiveData.postValue() is used from background threads; setValue() only on the UI thread.
 */
public class ChatViewModel extends AndroidViewModel {

    private final CommunicationRepository repo;
    private final MutableLiveData<List<ChatMessage>> messages = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Integer> pending = new MutableLiveData<>(0);
    private final MutableLiveData<String> status = new MutableLiveData<>(null);
    private final MutableLiveData<String> error = new MutableLiveData<>(null);

    private Subscription messagesSub = Subscription.NONE;
    @Nullable private ChatOutbox outbox;
    @Nullable private String groupId;

    public ChatViewModel(@NonNull Application app) {
        super(app);
        repo = ServiceLocator.get(app).communicationRepository();
    }

    public LiveData<List<ChatMessage>> getMessages() {
        return messages;
    }

    public LiveData<Integer> getPending() {
        return pending;
    }

    public LiveData<String> getStatus() {
        return status;
    }

    public LiveData<String> getError() {
        return error;
    }

    public void start(User me, String gid) {
        if (gid.equals(groupId)) return;
        stopOutbox();
        messagesSub.cancel();
        groupId = gid;
        messagesSub = repo.observeMessages(gid, new Callback<List<ChatMessage>>() {
            @Override
            public void onSuccess(List<ChatMessage> value) {
                error.setValue(null);
                messages.setValue(value);
            }

            @Override
            public void onError(AppError e) {
                error.setValue(e.getMessage());
            }
        });
        outbox = new ChatOutbox(50, m -> repo.sendMessageBlocking(gid, me, m), new ChatOutbox.Listener() {
            @Override
            public void onPendingChanged(int n) {
                pending.postValue(n);                       // called on the outbox thread
                if (n == 0) status.postValue(null);
            }

            @Override
            public void onDelivered(ChatOutbox.Outgoing message) {
                // the Firestore listener shows the delivered message
            }

            @Override
            public void onRetrying(ChatOutbox.Outgoing message, int attempt, long waitMillis) {
                status.postValue("No connection. Retrying in " + (waitMillis / 1000 + 1) + " s (attempt " + attempt + ")");
            }
        }, 1000, 16_000);
        outbox.start();
    }

    /** UI thread: validate, then hand the message to a pool thread so the UI never blocks. */
    public boolean send(@Nullable String raw) {
        String text = raw == null ? "" : raw.trim();
        ChatOutbox box = outbox;
        if (text.isEmpty() || box == null) return false;
        if (text.length() > 1000) {
            error.setValue("Message is longer than 1000 characters");
            return false;
        }
        String clientId = UUID.randomUUID().toString().replace("-", "");
        AppExecutors.get().io().execute(() -> {
            try {
                box.enqueue(clientId, text);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IllegalStateException e) {
                error.postValue("Chat closed. Reopen it to send.");
            }
        });
        return true;
    }

    private void stopOutbox() {
        if (outbox != null) {
            outbox.stop();
            outbox = null;
        }
    }

    @Override
    protected void onCleared() {
        messagesSub.cancel();
        stopOutbox();                                       // safe stop of the consumer thread
    }
}
