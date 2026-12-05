package com.fyporbit.app.ui.auth;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.fyporbit.app.R;
import com.google.android.material.textfield.TextInputLayout;

import org.junit.Test;
import org.junit.runner.RunWith;

/** P0 acceptance: an empty email shows an inline field error and nothing is sent. */
@RunWith(AndroidJUnit4.class)
public class LoginActivityTest {

    @Test
    public void emptyEmail_showsInlineError() {
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            onView(withId(R.id.passwordInput)).perform(scrollTo(), replaceText("anything"), closeSoftKeyboard());
            onView(withId(R.id.signInButton)).perform(scrollTo(), click());
            scenario.onActivity(activity -> {
                TextInputLayout email = activity.findViewById(R.id.emailLayout);
                TextInputLayout password = activity.findViewById(R.id.passwordLayout);
                assertEquals("Email is required", String.valueOf(email.getError()));
                assertNull(password.getError());
            });
        }
    }
}
