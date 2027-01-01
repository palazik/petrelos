// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.view.View;

public abstract class FragmentTransaction {
    public static final int TRANSIT_ENTER_MASK = 0x1000, TRANSIT_EXIT_MASK = 0x2000, TRANSIT_UNSET = -1, TRANSIT_NONE = 0, TRANSIT_FRAGMENT_OPEN = 1 | TRANSIT_ENTER_MASK,
        TRANSIT_FRAGMENT_CLOSE = 2 | TRANSIT_EXIT_MASK, TRANSIT_FRAGMENT_FADE = 3 | TRANSIT_ENTER_MASK;

    public abstract FragmentTransaction add(Fragment fragment, String tag);
    public abstract FragmentTransaction add(int container, Fragment fragment);
    public abstract FragmentTransaction add(int container, Fragment fragment, String tag);
    public abstract FragmentTransaction replace(int container, Fragment fragment);
    public abstract FragmentTransaction replace(int container, Fragment fragment, String tag);
    public abstract FragmentTransaction remove(Fragment fragment);
    public abstract FragmentTransaction hide(Fragment fragment);
    public abstract FragmentTransaction show(Fragment fragment);
    public abstract FragmentTransaction detach(Fragment fragment);
    public abstract FragmentTransaction attach(Fragment fragment);
    public abstract FragmentTransaction setPrimaryNavigationFragment(Fragment fragment);
    public abstract boolean isEmpty();
    public abstract FragmentTransaction setCustomAnimations(int enter, int exit);
    public abstract FragmentTransaction setCustomAnimations(int enter, int exit, int popEnter, int popExit);
    public abstract FragmentTransaction addSharedElement(View view, String name);
    public abstract FragmentTransaction setTransition(int transition);
    public abstract FragmentTransaction setTransitionStyle(int style);
    public abstract FragmentTransaction addToBackStack(String name);
    public abstract boolean isAddToBackStackAllowed();
    public abstract FragmentTransaction disallowAddToBackStack();
    public abstract FragmentTransaction setBreadCrumbTitle(int id);
    public abstract FragmentTransaction setBreadCrumbTitle(CharSequence text);
    public abstract FragmentTransaction setBreadCrumbShortTitle(int id);
    public abstract FragmentTransaction setBreadCrumbShortTitle(CharSequence text);
    public abstract FragmentTransaction setReorderingAllowed(boolean on);
    public FragmentTransaction setAllowOptimization(boolean on) { return setReorderingAllowed(on); }
    public abstract FragmentTransaction runOnCommit(Runnable action);
    public abstract int commit();
    public abstract int commitAllowingStateLoss();
    public abstract void commitNow();
    public abstract void commitNowAllowingStateLoss();
}
