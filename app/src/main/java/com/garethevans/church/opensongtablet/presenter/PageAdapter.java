package com.garethevans.church.opensongtablet.presenter;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.Lifecycle;
import androidx.viewpager2.adapter.FragmentStateAdapter;

public class PageAdapter extends FragmentStateAdapter {

    private final SongSectionsFragment songSectionsFragment = new SongSectionsFragment();
    private final AdvancedFragment advancedFragment = new AdvancedFragment();
    public final Fragment[] menuFragments = {songSectionsFragment, advancedFragment};

    private int openMenu = 1;

    public PageAdapter(@NonNull FragmentManager fragmentManager, Lifecycle lifecycle) {
        super(fragmentManager, lifecycle);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        openMenu = 1;
        return menuFragments[position];
    }

    @Override
    public int getItemCount() {
        return 2;
    }

    public SongSectionsFragment getSongSectionsFragment() {
        return songSectionsFragment;
    }

    public boolean isSongMenu() {
        return openMenu == 1;
    }
}