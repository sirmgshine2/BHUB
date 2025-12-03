package com.bhubx2.burmahub2;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class PasswordActivity extends AppCompatActivity {

    private static final String CORRECT_SEQUENCE = "1342";
    private static final String PREFS_NAME = "AppPrefs";
    private static final String KEY_LAST_UNLOCK_TIMESTAMP = "LastUnlockTimestamp";
    private static final long UNLOCK_DURATION = 24 * 60 * 60 * 1000L; // 24 hours in milliseconds

    private SnakeGameView snakeGameView;
    private final StringBuilder enteredSequence = new StringBuilder();

    // ImageButtons for dynamic updates
    private ImageButton imageButton1, imageButton2, imageButton3, imageButton4;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Check if 24-hour unlock is active
        if (is24HourUnlockActive()) {
            // Skip password screen and go directly to MainActivity
            startActivity(new Intent(PasswordActivity.this, MainActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_password);

        // Initialize SnakeGameView
        snakeGameView = new SnakeGameView(this);
        FrameLayout gameViewContainer = findViewById(R.id.game_view_container);
        gameViewContainer.addView(snakeGameView);

        // Initialize ImageButtons
        imageButton1 = findViewById(R.id.image_button_1); // Ensure IDs match your XML
        imageButton2 = findViewById(R.id.image_button_2);
        imageButton3 = findViewById(R.id.image_button_3);
        imageButton4 = findViewById(R.id.image_button_4);

        Button confirmButton = findViewById(R.id.button_confirm);
        Button unlock24HourButton = findViewById(R.id.button_never_lock);

        // Set button listeners
        imageButton1.setOnClickListener(v -> {
            animateButton(v);
            handlePasswordInput("1");
            updateImageButton(imageButton1, R.drawable.first_up1);
            handleGameControl("UP");
        });

        imageButton2.setOnClickListener(v -> {
            animateButton(v);
            handlePasswordInput("2");
            updateImageButton(imageButton2, R.drawable.down2);
            handleGameControl("DOWN");
        });

        imageButton3.setOnClickListener(v -> {
            animateButton(v);
            handlePasswordInput("3");
            updateImageButton(imageButton3, R.drawable.left3);
            handleGameControl("LEFT");
        });

        imageButton4.setOnClickListener(v -> {
            animateButton(v);
            handlePasswordInput("4");
            updateImageButton(imageButton4, R.drawable.right4);
            handleGameControl("RIGHT");
        });

        // Confirm button logic
        confirmButton.setOnClickListener(v -> {
            animateButton(v);
            if (enteredSequence.toString().equals(CORRECT_SEQUENCE)) {
                Toast.makeText(this, "Unlocked!", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(PasswordActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
            } else {
                Toast.makeText(this, "1342 လို့ အရင်နှိပ်ပါ!", Toast.LENGTH_SHORT).show();
                resetPasswordButtons(imageButton1, imageButton2, imageButton3, imageButton4);
            }
        });

        // 24-Hour Unlock button logic
        unlock24HourButton.setOnClickListener(v -> {
            animateButton(v);
            if (enteredSequence.toString().equals(CORRECT_SEQUENCE)) {
                save24HourUnlock();
                Toast.makeText(this, "တစ်ရက် Unlocked !", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(PasswordActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
            } else {
                Toast.makeText(this, "1342 လို့ အရင်နှိပ်ပါ! - 24-hour unlock!", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Checks if 24-hour unlock is active.
     */
    private boolean is24HourUnlockActive() {
        SharedPreferences preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        long lastUnlockTimestamp = preferences.getLong(KEY_LAST_UNLOCK_TIMESTAMP, 0);
        long currentTime = System.currentTimeMillis();
        return (currentTime - lastUnlockTimestamp) < UNLOCK_DURATION;
    }

    /**
     * Saves the current timestamp as the last unlock time.
     */
    private void save24HourUnlock() {
        SharedPreferences preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        preferences.edit().putLong(KEY_LAST_UNLOCK_TIMESTAMP, System.currentTimeMillis()).apply();
    }

    /**
     * Animates button click.
     */
    private void animateButton(android.view.View view) {
        view.animate().scaleX(1.1f).scaleY(1.1f).setDuration(100).withEndAction(() ->
                view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100)
        ).start();
    }

    /**
     * Updates the image of an ImageButton dynamically.
     */
    private void updateImageButton(ImageButton imageButton, int drawableResId) {
        try {
            imageButton.setImageResource(drawableResId);
        } catch (Exception e) {
            Toast.makeText(this, "Error updating button image", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Handles password input functionality.
     */
    private void handlePasswordInput(String number) {
        if (enteredSequence.length() < CORRECT_SEQUENCE.length()) {
            enteredSequence.append(number);

            // Highlight confirm and never lock buttons when the correct sequence is complete
            if (enteredSequence.toString().equals(CORRECT_SEQUENCE)) {
                findViewById(R.id.button_confirm).setBackgroundColor(getResources().getColor(android.R.color.holo_red_dark));
                findViewById(R.id.button_never_lock).setBackgroundColor(getResources().getColor(android.R.color.holo_orange_light));
            }
        }
    }

    /**
     * Handles game control functionality.
     */
    private void handleGameControl(String direction) {
        snakeGameView.setDirection(direction);
    }

    /**
     * Resets password input buttons and ImageButtons to their original state.
     */
    private void resetPasswordButtons(ImageButton... buttons) {
        enteredSequence.setLength(0);
        for (ImageButton button : buttons) {
            button.setBackgroundResource(R.drawable.button_background);
        }

        // Reset ImageButtons to default images
        imageButton1.setImageResource(R.drawable.first_up1);
        imageButton2.setImageResource(R.drawable.down2);
        imageButton3.setImageResource(R.drawable.left3);
        imageButton4.setImageResource(R.drawable.right4);

        // Reset confirm and never lock button colors
        findViewById(R.id.button_confirm).setBackgroundResource(R.drawable.button_background);
        findViewById(R.id.button_never_lock).setBackgroundResource(R.drawable.button_background);
    }
}
