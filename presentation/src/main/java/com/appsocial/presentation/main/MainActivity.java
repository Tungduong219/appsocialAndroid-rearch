package com.appsocial.presentation.main;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import com.appsocial.presentation.R;
import com.appsocial.presentation.chat.ChatListFragment;
import com.appsocial.presentation.common.NotificationHelper;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.common.SensorLifecycleBridge;
import com.appsocial.presentation.compose.ComposePostFragment;
import com.appsocial.presentation.databinding.ActivityMainBinding;
import com.appsocial.presentation.feed.HomeFragment;
import com.appsocial.presentation.friends.FriendsFragment;
import com.appsocial.presentation.friends.SearchFragment;
import com.appsocial.presentation.friends.UserDetailFragment;
import com.appsocial.presentation.profile.ProfileFragment;

/**
 * Single-activity host using ViewPager2 so only the active tab Fragment enters RESUMED lifecycle,
 * eliminating background CameraX and Sensor leaks across tabs.
 */
public final class MainActivity extends AppCompatActivity {

    public static final int TAB_HOME = 0;
    public static final int TAB_FRIENDS = 1;
    public static final int TAB_POST = 2;
    public static final int TAB_CHAT = 3;
    public static final int TAB_PROFILE = 4;

    private ActivityMainBinding binding;
    private MainViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        PresentationHost host = (PresentationHost) getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(MainViewModel.class);

        getLifecycle().addObserver(new SensorLifecycleBridge(
                host.getPrivacyController(),
                binding.privacyOverlay,
                binding.viewPager
        ));

        setupViewPager();
        setupBottomNav();
        observeBadges();
        requestNotificationPermission();

        if (savedInstanceState == null && "FRIENDS".equals(getIntent().getStringExtra("OPEN_TAB"))) {
            switchTab(TAB_FRIENDS);
        } else {
            highlightTab(TAB_HOME);
        }
        viewModel.startObserving();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && "FRIENDS".equals(intent.getStringExtra("OPEN_TAB"))) {
            switchTab(TAB_FRIENDS);
        }
    }

    private void setupViewPager() {
        binding.viewPager.setUserInputEnabled(false);
        binding.viewPager.setOffscreenPageLimit(1);
        binding.viewPager.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                switch (position) {
                    case TAB_FRIENDS: return new FriendsFragment();
                    case TAB_POST: return new ComposePostFragment();
                    case TAB_CHAT: return new ChatListFragment();
                    case TAB_PROFILE: return new ProfileFragment();
                    case TAB_HOME:
                    default: return new HomeFragment();
                }
            }

            @Override
            public int getItemCount() {
                return 5;
            }
        });
    }

    private void setupBottomNav() {
        binding.navHome.setOnClickListener(v -> switchTab(TAB_HOME));
        binding.navFriends.setOnClickListener(v -> switchTab(TAB_FRIENDS));
        binding.navCamera.setOnClickListener(v -> switchTab(TAB_POST));
        binding.navChat.setOnClickListener(v -> switchTab(TAB_CHAT));
        binding.navProfile.setOnClickListener(v -> switchTab(TAB_PROFILE));
    }

    public void switchTab(int tabIndex) {
        closeOverlayFragments();
        binding.viewPager.setCurrentItem(tabIndex, false);
        highlightTab(tabIndex);
    }

    public void openSearch() {
        showOverlayFragment(new SearchFragment(), "search");
    }

    public void showUserDetail(String uid) {
        if (uid == null || uid.trim().isEmpty()) {
            return;
        }
        showOverlayFragment(UserDetailFragment.newInstance(uid), "user_detail_" + uid);
    }

    public void closeOverlayFragments() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
        binding.overlayFragmentContainer.setVisibility(View.GONE);
    }

    private void showOverlayFragment(Fragment fragment, String tag) {
        binding.overlayFragmentContainer.setVisibility(View.VISIBLE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.overlayFragmentContainer, fragment, tag)
                .addToBackStack(tag)
                .commit();
    }

    @Override
    public void onBackPressed() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack();
            if (fm.getBackStackEntryCount() <= 1) {
                binding.overlayFragmentContainer.setVisibility(View.GONE);
            }
            return;
        }
        super.onBackPressed();
    }

    private void highlightTab(int tabIndex) {
        View[] icons = {
                binding.imgNavHome,
                binding.imgNavFriends,
                binding.imgNavCamera,
                binding.imgNavChat,
                binding.imgNavProfile
        };
        for (int i = 0; i < icons.length; i++) {
            icons[i].setAlpha(i == tabIndex ? 1.0f : 0.4f);
        }
    }

    private void observeBadges() {
        viewModel.getPendingFriendCount().observe(this, count -> {
            if (count != null && count > 0) {
                binding.tvFriendsBadge.setVisibility(View.VISIBLE);
                binding.tvFriendsBadge.setText(String.valueOf(count));
            } else {
                binding.tvFriendsBadge.setVisibility(View.GONE);
            }
        });

        viewModel.getUnreadChatCount().observe(this, count -> {
            if (count != null && count > 0) {
                binding.tvChatBadge.setVisibility(View.VISIBLE);
                binding.tvChatBadge.setText(String.valueOf(count));
            } else {
                binding.tvChatBadge.setVisibility(View.GONE);
            }
        });

        viewModel.getNewRequestAlert().observe(this, req -> {
            if (req != null) {
                NotificationHelper.showFriendRequestNotification(
                        this,
                        "Lời mời kết bạn mới",
                        req.getFromDisplayName() + " vừa gửi cho bạn lời mời kết bạn."
                );
                viewModel.clearRequestAlert();
            }
        });
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        101
                );
            }
        }
    }
}
