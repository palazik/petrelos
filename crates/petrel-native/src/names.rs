// SPDX-License-Identifier: GPL-3.0-or-later
//! Functions that are the same in every C library. Apps get those that this program has itself.

/// Lists functions of this program's C library with their names.
macro_rules! same {
    ($($name:ident)*) => {
        // Some of them are known with what they take in other places. Here only their places matter.
        #[allow(clashing_extern_declarations)]
        mod there {
            unsafe extern "C" {
                $(pub fn $name();)*
            }
        }
        pub const SAME: &[(&str, unsafe extern "C" fn())] = &[$((stringify!($name), there::$name)),*];
    };
}

same! {
    __ctype_get_mb_cur_max __fbufsize __flbf __fpclassify __fpclassifyf __fpclassifyl __fpending
    __fpurge __freadable __freading __fsetlocking __fwritable __fwriting __libc_current_sigrtmax
    __sched_cpucount __signbit __signbitf __signbitl abs accept accept4 acct acos acosf acosh acoshf
    acoshl acosl adjtimex alarm aligned_alloc alphasort asctime asctime_r asin asinf asinh asinhf
    asinhl asinl asprintf atan atan2 atan2f atan2l atanf atanh atanhf atanhl atanl atof atoi atol
    atoll bind bsearch btowc c16rtomb c32rtomb cabs cabsf cabsl cacos cacosf cacosh cacoshf cacoshl
    cacosl call_once calloc capget capset carg cargf cargl casin casinf casinh casinhf casinhl
    casinl catan catanf catanh catanhf catanhl catanl catclose catgets catopen cbrt cbrtf cbrtl ccos
    ccosf ccosh ccoshf ccoshl ccosl ceil ceilf ceill cexp cexpf cexpl cfgetispeed cfgetospeed
    cfmakeraw cfsetispeed cfsetospeed cfsetspeed chdir chown chroot cimag cimagf cimagl clearenv
    clearerr clearerr_unlocked clock clock_adjtime clock_getcpuclockid clock_getres clock_gettime
    clock_nanosleep clock_settime clog clogf clogl clone close closedir closelog cnd_broadcast
    cnd_destroy cnd_init cnd_signal cnd_timedwait cnd_wait conj conjf conjl connect copy_file_range
    copysign copysignf copysignl cos cosf cosh coshf coshl cosl cpow cpowf cpowl cproj cprojf cprojl
    creal crealf creall csin csinf csinh csinhf csinhl csinl csqrt csqrtf csqrtl ctan ctanf ctanh
    ctanhf ctanhl ctanl ctermid ctime ctime_r delete_module difftime dirfd dirname div dn_expand
    dprintf drand48 drem dremf dup dup2 dup3 duplocale endgrent endhostent endmntent endnetent
    endprotoent endpwent endservent endutent epoll_create epoll_create1 epoll_ctl epoll_wait erand48
    erf erfc erfcf erfcl erff erfl ether_aton ether_aton_r ether_ntoa ether_ntoa_r eventfd
    eventfd_read eventfd_write execl execle execlp execv execve execvp execvpe exp exp2 exp2f exp2l
    expf expl expm1 expm1f expm1l fabs fabsf fabsl fallocate fchdir fchmod fchmodat fchown fchownat
    fclose fcntl fdatasync fdim fdimf fdiml fdopen fdopendir feclearexcept fegetenv fegetexceptflag
    fegetround feholdexcept feof feof_unlocked feraiseexcept ferror ferror_unlocked fesetenv
    fesetexceptflag fesetround fetestexcept feupdateenv fexecve ffs ffsl ffsll fgetc fgetc_unlocked
    fgetpos fgets fgets_unlocked fgetwc fgetws fgetxattr fileno fileno_unlocked finite finitef
    flistxattr flock flockfile floor floorf floorl fma fmaf fmal fmax fmaxf fmaxl fmemopen fmin
    fminf fminl fmod fmodf fmodl fnmatch fpathconf fputwc fputws fread fread_unlocked free
    freeifaddrs freelocale fremovexattr frexp frexpf frexpl fscanf fseek fseeko fsetpos fsetxattr
    fstat fstatfs fstatvfs fsync ftell ftello ftok ftruncate ftrylockfile ftw funlockfile futimens
    futimes futimesat fwide fwprintf fwscanf get_avphys_pages get_phys_pages getauxval getc
    getc_unlocked getcwd getdelim getdomainname getenv getgrent getgrgid getgrgid_r getgrnam
    getgrnam_r getgrouplist getgroups gethostbyaddr gethostbyaddr_r gethostbyname gethostbyname2
    gethostbyname2_r gethostbyname_r gethostent gethostname getifaddrs getitimer getline getloadavg
    getlogin getlogin_r getmntent getmntent_r getnetbyaddr getnetbyname getnetent getopt getopt_long
    getopt_long_only getpagesize getpeername getpgid getpgrp getpid getppid getpriority
    getprotobyname getprotobynumber getprotoent getpwent getpwnam getpwnam_r getpwuid getpwuid_r
    getrandom getresgid getresuid getrlimit getrusage getservbyname getservbyport getservent getsid
    getsockname getsockopt getsubopt gettimeofday getutent getwc getxattr glob globfree gmtime
    gmtime_r grantpt hasmntopt hcreate hcreate_r hdestroy hdestroy_r herror hsearch hsearch_r
    hstrerror htonl htons hypot hypotf hypotl iconv iconv_close iconv_open if_freenameindex
    if_indextoname if_nameindex if_nametoindex ilogb ilogbf ilogbl imaxabs imaxdiv inet_addr
    inet_aton inet_lnaof inet_makeaddr inet_netof inet_network inet_ntoa inet_ntop inet_pton
    init_module initgroups initstate inotify_add_watch inotify_init inotify_init1 inotify_rm_watch
    insque ioctl isalnum isalnum_l isalpha isalpha_l isascii isatty isblank isblank_l iscntrl
    iscntrl_l isdigit isdigit_l isgraph isgraph_l islower islower_l isprint isprint_l ispunct
    ispunct_l isspace isspace_l isupper isupper_l iswalnum iswalnum_l iswalpha iswalpha_l iswblank
    iswblank_l iswcntrl iswcntrl_l iswctype iswctype_l iswdigit iswdigit_l iswgraph iswgraph_l
    iswlower iswlower_l iswprint iswprint_l iswpunct iswpunct_l iswspace iswspace_l iswupper
    iswupper_l iswxdigit iswxdigit_l isxdigit isxdigit_l j0 j0f j1 j1f jn jnf jrand48 kill killpg
    klogctl labs lchown lcong48 ldexp ldexpf ldexpl ldiv lfind lgamma lgamma_r lgammaf lgammaf_r
    lgammal lgammal_r lgetxattr link linkat listen listxattr llabs lldiv llistxattr llrint llrintf
    llrintl llround llroundf llroundl localeconv localtime localtime_r lockf log log10 log10f log10l
    log1p log1pf log1pl log2 log2f log2l logb logbf logbl logf logl lrand48 lremovexattr lrint
    lrintf lrintl lround lroundf lroundl lsearch lseek lsetxattr lutimes madvise malloc
    malloc_usable_size mblen mbrlen mbrtoc16 mbrtoc32 mbrtowc mbsinit mbsnrtowcs mbsrtowcs mbstowcs
    mbtowc memalign memccpy memchr memcmp memcpy memfd_create memmem memmove mempcpy memrchr memset
    mincore mkdtemp mkfifo mkfifoat mknod mknodat mkostemp mkostemps mkstemp mkstemps mktemp mktime
    mlock mlock2 mlockall mmap modf modff modfl mount mprotect mrand48 mremap msgctl msgget msgrcv
    msgsnd msync mtx_destroy mtx_init mtx_lock mtx_timedlock mtx_trylock mtx_unlock munlock
    munlockall munmap nan nanf nanl nanosleep nearbyint nearbyintf nearbyintl newlocale nextafter
    nextafterf nextafterl nexttoward nexttowardf nexttowardl nftw nice nl_langinfo nl_langinfo_l
    nrand48 ns_name_uncompress ntohl ntohs open_memstream open_wmemstream openlog openpty pathconf
    pause pclose personality pipe pipe2 poll popen posix_fadvise posix_fallocate posix_madvise
    posix_memalign posix_openpt posix_spawn posix_spawn_file_actions_addchdir_np
    posix_spawn_file_actions_addclose posix_spawn_file_actions_adddup2
    posix_spawn_file_actions_addfchdir_np posix_spawn_file_actions_addopen
    posix_spawn_file_actions_destroy posix_spawn_file_actions_init posix_spawnattr_destroy
    posix_spawnattr_getflags posix_spawnattr_getpgroup posix_spawnattr_getschedparam
    posix_spawnattr_getschedpolicy posix_spawnattr_init posix_spawnattr_setflags
    posix_spawnattr_setpgroup posix_spawnattr_setschedparam posix_spawnattr_setschedpolicy
    posix_spawnp pow powf powl prctl pread preadv preadv2 prlimit process_vm_readv process_vm_writev
    pthread_attr_destroy pthread_attr_getdetachstate pthread_attr_getguardsize
    pthread_attr_getinheritsched pthread_attr_getschedparam pthread_attr_getschedpolicy
    pthread_attr_getscope pthread_attr_getstack pthread_attr_getstacksize
    pthread_attr_setdetachstate pthread_attr_setguardsize pthread_attr_setinheritsched
    pthread_attr_setschedparam pthread_attr_setschedpolicy pthread_attr_setscope
    pthread_attr_setstack pthread_attr_setstacksize pthread_barrier_destroy pthread_barrier_init
    pthread_barrier_wait pthread_barrierattr_destroy pthread_barrierattr_getpshared
    pthread_barrierattr_init pthread_barrierattr_setpshared pthread_cond_broadcast
    pthread_cond_destroy pthread_cond_init pthread_cond_signal pthread_condattr_destroy
    pthread_condattr_getclock pthread_condattr_getpshared pthread_condattr_init
    pthread_condattr_setclock pthread_condattr_setpshared pthread_detach pthread_equal pthread_exit
    pthread_getattr_np pthread_getcpuclockid pthread_getname_np pthread_getschedparam
    pthread_getspecific pthread_join pthread_key_create pthread_key_delete pthread_kill
    pthread_mutex_destroy pthread_mutex_init pthread_mutexattr_destroy pthread_mutexattr_getprotocol
    pthread_mutexattr_getpshared pthread_mutexattr_gettype pthread_mutexattr_init
    pthread_mutexattr_setprotocol pthread_mutexattr_setpshared pthread_mutexattr_settype
    pthread_once pthread_rwlock_destroy pthread_rwlock_init pthread_rwlock_rdlock
    pthread_rwlock_timedrdlock pthread_rwlock_timedwrlock pthread_rwlock_tryrdlock
    pthread_rwlock_trywrlock pthread_rwlock_unlock pthread_rwlock_wrlock pthread_rwlockattr_destroy
    pthread_rwlockattr_getpshared pthread_rwlockattr_init pthread_rwlockattr_setpshared pthread_self
    pthread_setname_np pthread_setschedparam pthread_setschedprio pthread_setspecific
    pthread_spin_destroy pthread_spin_init pthread_spin_lock pthread_spin_trylock
    pthread_spin_unlock ptrace ptsname ptsname_r putenv pututline putwc pwrite pwritev pwritev2
    qsort quotactl raise rand rand_r random read readahead readdir readdir_r readv realloc
    reallocarray realpath reboot recv recvfrom recvmmsg recvmsg regcomp regerror regexec regfree
    remainder remainderf remainderl removexattr remque remquo remquof remquol res_mkquery res_query
    res_search rewind rewinddir rint rintf rintl round roundf roundl scalb scalbf scalbln scalblnf
    scalblnl scalbn scalbnf scalbnl scandir sched_get_priority_max sched_get_priority_min
    sched_getaffinity sched_getcpu sched_getparam sched_getscheduler sched_rr_get_interval
    sched_setaffinity sched_setparam sched_setscheduler sched_yield seed48 seekdir select semctl
    semget semop semtimedop send sendfile sendmmsg sendmsg sendto setbuffer setdomainname setegid
    setenv seteuid setfsgid setfsuid setgid setgrent setgroups sethostent sethostname setitimer
    setlinebuf setlocale setlogmask setmntent setnetent setns setpgid setpgrp setpriority
    setprotoent setpwent setregid setresgid setresuid setreuid setrlimit setservent setsid
    setsockopt setstate settimeofday setuid setutent setxattr shmat shmctl shmdt shmget shutdown
    sigaltstack sighold sigignore siginterrupt signal significand significandf sigqueue sigrelse sin
    sincos sincosf sincosl sinf sinh sinhf sinhl sinl sleep snprintf socket socketpair splice
    sprintf sqrt sqrtf sqrtl srand srand48 srandom sscanf statx stpcpy stpncpy strcasecmp
    strcasecmp_l strcasestr strcat strchr strchrnul strcmp strcoll strcoll_l strcpy strcspn strdup
    strerror strerror_l strftime strftime_l strlcat strlcpy strlen strncasecmp strncasecmp_l strncat
    strncmp strncpy strndup strnlen strpbrk strptime strrchr strsep strsignal strspn strstr strtod
    strtod_l strtof strtof_l strtoimax strtok strtok_r strtol strtold strtold_l strtoll strtoul
    strtoull strtoumax strxfrm strxfrm_l swab swapoff swapon swprintf swscanf symlink symlinkat sync
    sync_file_range syncfs syscall sysinfo syslog system tan tanf tanh tanhf tanhl tanl tcdrain
    tcflow tcflush tcgetattr tcgetpgrp tcgetsid tcsendbreak tcsetattr tcsetpgrp tdelete tdestroy tee
    telldir tempnam tfind tgamma tgammaf tgammal thrd_create thrd_current thrd_detach thrd_equal
    thrd_exit thrd_join thrd_sleep thrd_yield time timegm timer_create timer_delete timer_getoverrun
    timer_gettime timer_settime timerfd_create timerfd_gettime timerfd_settime times timespec_get
    tmpnam toascii tolower tolower_l toupper toupper_l towctrans towctrans_l towlower towlower_l
    towupper towupper_l trunc truncf truncl tsearch tss_create tss_delete tss_get tss_set ttyname
    ttyname_r twalk tzset umask umount umount2 uname ungetc ungetwc unlockpt unsetenv unshare
    uselocale usleep utime utimensat utimes utmpname vasprintf vdprintf vfscanf vfwprintf vfwscanf
    vmsplice vsnprintf vsprintf vsscanf vswprintf vswscanf vsyslog wait wait4 waitid waitpid wcpcpy
    wcpncpy wcrtomb wcscasecmp wcscasecmp_l wcscat wcschr wcscmp wcscoll wcscoll_l wcscpy wcscspn
    wcsdup wcsftime wcsftime_l wcslen wcsncasecmp wcsncasecmp_l wcsncat wcsncmp wcsncpy wcsnlen
    wcsnrtombs wcspbrk wcsrchr wcsrtombs wcsspn wcsstr wcstod wcstof wcstoimax wcstok wcstol wcstold
    wcstoll wcstombs wcstoul wcstoull wcstoumax wcswidth wcsxfrm wcsxfrm_l wctob wctomb wctrans
    wctrans_l wctype wctype_l wcwidth wmemchr wmemcmp wmemcpy wmemmove wmemset writev y0 y0f y1 y1f
    yn ynf
}
