package com.bhubx2.burmahub2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Random;

public class SnakeGameView extends View {

    private final int blockSize = 50;
    private int numBlocksX;
    private int numBlocksY;

    private ArrayList<int[]> snake = new ArrayList<>();
    private int[] food = new int[2];
    private String direction = "RIGHT";
    private boolean isGameOver = false;
    private boolean isCollisionWarning = false;  // New: track if a collision is detected
    private int score = 0;

    private Paint paint = new Paint();
    private Random random = new Random();
    private Handler handler = new Handler();
    private final int initialDelay = 300;
    private int delay = initialDelay;

    private final int turnTime = 500;  // New: time (ms) to allow a turn before game over

    public SnakeGameView(Context context) {
        super(context);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);

        // Calculate grid dimensions
        numBlocksX = w / blockSize;
        numBlocksY = h / blockSize;

        // Initialize game after size is known
        resetGame();

        // Start the game loop
        handler.postDelayed(gameLoop, delay);
    }

    private void resetGame() {
        snake.clear();
        snake.add(new int[]{5, 5});
        direction = "RIGHT";
        generateFood();
        isGameOver = false;
        isCollisionWarning = false;
        score = 0;
        delay = initialDelay;
    }

    private void generateFood() {
        boolean isOnSnake;
        do {
            isOnSnake = false;
            food[0] = random.nextInt(numBlocksX);
            food[1] = random.nextInt(numBlocksY);

            // Check if food is placed on the snake
            for (int[] part : snake) {
                if (part[0] == food[0] && part[1] == food[1]) {
                    isOnSnake = true;
                    break;
                }
            }
        } while (isOnSnake);
    }

    private Runnable gameLoop = new Runnable() {
        @Override
        public void run() {
            if (!isGameOver) {
                updateGame();
                invalidate();
                handler.postDelayed(this, delay);
            }
        }
    };

    private String originalDirection = ""; // New: Track the direction during collision warning

    private void updateGame() {
        int[] head = snake.get(0);
        int newX = head[0];
        int newY = head[1];

        switch (direction) {
            case "UP":
                newY--;
                break;
            case "DOWN":
                newY++;
                break;
            case "LEFT":
                newX--;
                break;
            case "RIGHT":
                newX++;
                break;
        }

        // Check for wall collision or self-collision
        if ((newX < 0 || newY < 0 || newX >= numBlocksX || newY >= numBlocksY) || isSnakeCollision(newX, newY)) {

            // Check if it's already in warning state (collision was already detected)
            if (!isCollisionWarning) {
                // Trigger the warning state for "turn time"
                isCollisionWarning = true;
                originalDirection = direction;  // Track the direction when the collision warning was triggered

                // Postpone the game over state, allowing time for a turn
                handler.postDelayed(() -> {
                    // Only end the game if the player hasn't turned to a new direction
                    if (originalDirection.equals(direction)) {
                        isGameOver = true;
                        invalidate();  // Force view to refresh and display the "Game Over" message
                    }
                }, turnTime);
                return;
            }
        } else {
            // If no collision warning, reset the collision warning state
            isCollisionWarning = false;
        }

        // If no collision warning, proceed with normal update
        snake.add(0, new int[]{newX, newY});

        // Check if snake eats the food
        if (newX == food[0] && newY == food[1]) {
            generateFood();
            score++;
            // Increase speed (decrease delay) as snake eats more food
            delay = Math.max(100, initialDelay - score * 10);
        } else {
            // Remove the last part of the snake to keep the length constant
            snake.remove(snake.size() - 1);
        }
    }



    // New: Helper method to check for self-collision
    private boolean isSnakeCollision(int x, int y) {
        for (int[] part : snake) {
            if (part[0] == x && part[1] == y) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        canvas.drawColor(Color.BLACK);

        paint.setColor(Color.GREEN);
        for (int[] part : snake) {
            canvas.drawRect(part[0] * blockSize, part[1] * blockSize,
                    (part[0] + 1) * blockSize, (part[1] + 1) * blockSize, paint);
        }

        paint.setColor(Color.RED);
        canvas.drawRect(food[0] * blockSize, food[1] * blockSize,
                (food[0] + 1) * blockSize, (food[1] + 1) * blockSize, paint);

        // Draw score at the top of the screen
        paint.setColor(Color.WHITE);
        paint.setTextSize(50);
        canvas.drawText("Score: " + score, 50, 100, paint);

        if (isGameOver) {
            paint.setTextSize(100);
            canvas.drawText("Game Over!", getWidth() / 4f, getHeight() / 2f, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (isGameOver) {
            // Restart game when screen is touched after game over
            resetGame();
            handler.postDelayed(gameLoop, delay);
            return true;
        }

        float x = event.getX();
        float y = event.getY();

        int centerX = getWidth() / 2;
        int centerY = getHeight() / 2;

        // Ensure snake doesn't reverse direction
        if (Math.abs(x - centerX) > Math.abs(y - centerY)) {
            if (x > centerX && !direction.equals("LEFT")) {
                direction = "RIGHT";
            } else if (x < centerX && !direction.equals("RIGHT")) {
                direction = "LEFT";
            }
        } else {
            if (y > centerY && !direction.equals("UP")) {
                direction = "DOWN";
            } else if (y < centerY && !direction.equals("DOWN")) {
                direction = "UP";
            }
        }

        // Reset collision warning if the player manages to turn away
        isCollisionWarning = false;

        return super.onTouchEvent(event);
    }

    public void setDirection(String newDirection) {
        direction = newDirection;
    }
}
