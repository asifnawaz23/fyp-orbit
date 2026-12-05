package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.User;

import java.util.List;

/** Coordinator's archive of finished projects (P5). Every active role may read it. */
public interface ArchiveRepository {

    /** Live list of every archived project. Filtering happens on the phone (ArchiveFilter). */
    Subscription observeArchive(Callback<List<ArchiveProject>> callback);

    /**
     * Copies an APPROVED group's latest proposal revision into archive/{groupId} in one transaction.
     * Delivers false when that project is already archived (a retry or double tap changes nothing).
     */
    void archiveApprovedProject(User coordinator, String groupId, int year, Callback<Boolean> callback);
}
