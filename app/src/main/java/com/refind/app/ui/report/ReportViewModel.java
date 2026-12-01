package com.refind.app.ui.report;

import android.graphics.Bitmap;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.util.RepositoryCallback;

import java.util.List;

public class ReportViewModel extends ViewModel {

    public static class SubmitState {
        public final boolean loading;
        public final Report report;
        public final String error;

        public SubmitState(boolean loading, Report report, String error) {
            this.loading = loading;
            this.report = report;
            this.error = error;
        }
    }

    private final ReportRepository repository = new ReportRepository();
    private final MutableLiveData<SubmitState> submitState =
            new MutableLiveData<>(new SubmitState(false, null, null));
    private final MutableLiveData<List<Report>> reports = new MutableLiveData<>();

    private ListenerRegistration listRegistration;

    public LiveData<SubmitState> getSubmitState() {
        return submitState;
    }

    public LiveData<List<Report>> getReports() {
        return reports;
    }

    public void submitReport(Report report, Bitmap photo) {
        submitState.setValue(new SubmitState(true, null, null));
        repository.createReport(report, photo, new RepositoryCallback<Report>() {
            @Override
            public void onSuccess(Report data) {
                submitState.postValue(new SubmitState(false, data, null));
            }

            @Override
            public void onError(String message) {
                submitState.postValue(new SubmitState(false, null, message));
            }
        });
    }

    public void observeActiveReports(String type) {
        if (listRegistration != null) {
            listRegistration.remove();
        }
        listRegistration = repository.listenActiveReports(type, new RepositoryCallback<List<Report>>() {
            @Override
            public void onSuccess(List<Report> data) {
                reports.postValue(data);
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    public void observeMyReports(String uid) {
        if (listRegistration != null) {
            listRegistration.remove();
        }
        listRegistration = repository.listenMyReports(uid, 0, new RepositoryCallback<List<Report>>() {
            @Override
            public void onSuccess(List<Report> data) {
                reports.postValue(data);
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    @Override
    protected void onCleared() {
        if (listRegistration != null) {
            listRegistration.remove();
        }
    }
}
