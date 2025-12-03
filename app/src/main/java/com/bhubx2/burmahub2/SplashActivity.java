package com.bhubx2.burmahub2;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;

import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash); // Set splash screen layout

        // Delayed redirection to next activity
        new Handler().postDelayed(() -> {
            SharedPreferences preferences = getSharedPreferences("AppPreferences", MODE_PRIVATE);
            boolean isLocked = preferences.getBoolean("isLocked", true); // Default is true (locked)

            Intent intent;
            if (isLocked) {
                intent = new Intent(this, PasswordActivity.class);
            } else {
                intent = new Intent(this, MainActivity.class);
            }

            startActivity(intent);
            finish(); // Close SplashActivity
        }, 2000); // Show splash screen for 2 seconds
    }
}
