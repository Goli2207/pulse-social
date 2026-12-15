const REACTIONS = [
    { type: 'LIKE', emoji: '👍', label: 'Like' },
    { type: 'LOVE', emoji: '❤️', label: 'Love' },
    { type: 'HAHA', emoji: '😂', label: 'Haha' },
    { type: 'WOW', emoji: '😮', label: 'Wow' },
    { type: 'SAD', emoji: '😢', label: 'Sad' },
    { type: 'ANGRY', emoji: '😡', label: 'Angry' }
];

const API_BASE_URL = String(window.PULSE_API_BASE_URL || '').replace(/\/+$/, '');

const state = {
    token: localStorage.getItem('pulse_token') || null,
    currentUser: null,
    activeFeed: 'all',
    profileUser: null,
    page: 0,
    hasNext: false,
    posts: []
};

const els = {
    brandHomeBtn: document.getElementById('brandHomeBtn'),
    openComposerBtn: document.getElementById('openComposerBtn'),
    myProfileBtn: document.getElementById('myProfileBtn'),
    logoutBtn: document.getElementById('logoutBtn'),
    openAuthBtn: document.getElementById('openAuthBtn'),
    inlineComposerBanner: document.getElementById('inlineComposerBanner'),
    inlineComposerAvatar: document.getElementById('inlineComposerAvatar'),
    inlineComposerTrigger: document.getElementById('inlineComposerTrigger'),
    sidebarUserCard: document.getElementById('sidebarUserCard'),
    sidebarAvatar: document.getElementById('sidebarAvatar'),
    sidebarDisplayName: document.getElementById('sidebarDisplayName'),
    sidebarUsername: document.getElementById('sidebarUsername'),
    sidebarPostsCount: document.getElementById('sidebarPostsCount'),
    sidebarFollowersCount: document.getElementById('sidebarFollowersCount'),
    sidebarFollowingCount: document.getElementById('sidebarFollowingCount'),
    feedContainer: document.getElementById('feedContainer'),
    loadMoreBtn: document.getElementById('loadMoreBtn'),
    emptyFeedState: document.getElementById('emptyFeedState'),
    suggestedUsersList: document.getElementById('suggestedUsersList'),
    refreshSuggestedBtn: document.getElementById('refreshSuggestedBtn'),
    userSearchInput: document.getElementById('userSearchInput'),
    searchResultsDropdown: document.getElementById('searchResultsDropdown'),
    profileView: document.getElementById('profileView'),
    backToFeedBtn: document.getElementById('backToFeedBtn'),
    editProfileBtn: document.getElementById('editProfileBtn'),
    profileFollowBtn: document.getElementById('profileFollowBtn'),
    profileAvatar: document.getElementById('profileAvatar'),
    profileDisplayName: document.getElementById('profileDisplayName'),
    profileUsername: document.getElementById('profileUsername'),
    profileBio: document.getElementById('profileBio'),
    profilePostsCount: document.getElementById('profilePostsCount'),
    profileFollowersCount: document.getElementById('profileFollowersCount'),
    profileFollowingCount: document.getElementById('profileFollowingCount'),
    profileFollowersBtn: document.getElementById('profileFollowersBtn'),
    profileFollowingBtn: document.getElementById('profileFollowingBtn'),
    authModal: document.getElementById('authModal'),
    loginForm: document.getElementById('loginForm'),
    registerForm: document.getElementById('registerForm'),
    loginError: document.getElementById('loginError'),
    registerError: document.getElementById('registerError'),
    composerModal: document.getElementById('composerModal'),
    composerForm: document.getElementById('composerForm'),
    mediaDropzone: document.getElementById('mediaDropzone'),
    mediaFileInput: document.getElementById('mediaFileInput'),
    dropzonePlaceholder: document.getElementById('dropzonePlaceholder'),
    mediaPreviewContainer: document.getElementById('mediaPreviewContainer'),
    postCaptionInput: document.getElementById('postCaptionInput'),
    composerError: document.getElementById('composerError'),
    publishPostBtn: document.getElementById('publishPostBtn'),
    editProfileModal: document.getElementById('editProfileModal'),
    editProfileForm: document.getElementById('editProfileForm'),
    editDisplayNameInput: document.getElementById('editDisplayNameInput'),
    editBioInput: document.getElementById('editBioInput'),
    editAvatarInput: document.getElementById('editAvatarInput'),
    editProfileError: document.getElementById('editProfileError'),
    followListModal: document.getElementById('followListModal'),
    followListTitle: document.getElementById('followListTitle'),
    followListBody: document.getElementById('followListBody'),
    toast: document.getElementById('toast')
};

async function apiFetch(url, options = {}) {
    const headers = { ...(options.headers || {}) };
    if (state.token) {
        headers['Authorization'] = `Bearer ${state.token}`;
    }
    const isFormData = options.body instanceof FormData;
    if (!isFormData && options.body && !headers['Content-Type']) {
        headers['Content-Type'] = 'application/json';
    }

    const res = await fetch(`${API_BASE_URL}${url}`, { ...options, headers });
    const text = await res.text();
    let data = null;
    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = null;
    }

    if (!res.ok) {
        if (res.status === 401 && state.token) {
            clearSession();
        }
        throw new Error(data?.message || `Request failed (${res.status})`);
    }
    return data;
}

function showToast(msg) {
    els.toast.textContent = msg;
    els.toast.classList.remove('hidden');
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(() => els.toast.classList.add('hidden'), 3000);
}

function escapeHtml(str = '') {
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function formatTime(iso) {
    const diffSec = Math.floor((Date.now() - new Date(iso).getTime()) / 1000);
    if (diffSec < 60) return 'Just now';
    if (diffSec < 3600) return `${Math.floor(diffSec / 60)}m ago`;
    if (diffSec < 86400) return `${Math.floor(diffSec / 3600)}h ago`;
    if (diffSec < 604800) return `${Math.floor(diffSec / 86400)}d ago`;
    return new Date(iso).toLocaleDateString();
}

function renderAvatar(container, user) {
    if (user?.avatarUrl) {
        container.innerHTML = `<img src="${escapeHtml(user.avatarUrl)}" alt="${escapeHtml(user.displayName)}" />`;
    } else {
        const initials = (user?.displayName || user?.username || '?')
            .split(' ')
            .map(s => s[0])
            .join('')
            .slice(0, 2)
            .toUpperCase();
        container.textContent = initials;
    }
}

function setSession(token, user) {
    state.token = token;
    state.currentUser = user;
    localStorage.setItem('pulse_token', token);
    updateAuthUI();
}

function clearSession() {
    state.token = null;
    state.currentUser = null;
    localStorage.removeItem('pulse_token');
    updateAuthUI();
}

function updateAuthUI() {
    const loggedIn = Boolean(state.currentUser);
    els.openComposerBtn.classList.toggle('hidden', !loggedIn);
    els.myProfileBtn.classList.toggle('hidden', !loggedIn);
    els.logoutBtn.classList.toggle('hidden', !loggedIn);
    els.openAuthBtn.classList.toggle('hidden', loggedIn);
    els.inlineComposerBanner.classList.toggle('hidden', !loggedIn || Boolean(state.profileUser));
    els.sidebarUserCard.classList.toggle('hidden', !loggedIn);

    if (loggedIn) {
        renderAvatar(els.sidebarAvatar, state.currentUser);
        renderAvatar(els.inlineComposerAvatar, state.currentUser);
        els.sidebarDisplayName.textContent = state.currentUser.displayName;
        els.sidebarUsername.textContent = `@${state.currentUser.username}`;
        els.sidebarPostsCount.textContent = state.currentUser.postsCount;
        els.sidebarFollowersCount.textContent = state.currentUser.followersCount;
        els.sidebarFollowingCount.textContent = state.currentUser.followingCount;
    }
}

async function refreshCurrentUser() {
    if (!state.token) return;
    try {
        state.currentUser = await apiFetch('/api/auth/me');
        updateAuthUI();
    } catch {
        clearSession();
    }
}

function openModal(id) {
    document.getElementById(id).classList.remove('hidden');
}

function closeModal(id) {
    document.getElementById(id).classList.add('hidden');
}

function requireAuthOrPrompt() {
    if (state.currentUser) return true;
    openModal('authModal');
    showToast('Please sign in to interact');
    return false;
}

async function loadFeed(reset = true) {
    if (reset) {
        state.page = 0;
        state.posts = [];
    }

    const params = new URLSearchParams({
        page: String(state.page),
        size: '10'
    });

    if (state.profileUser) {
        params.set('authorId', String(state.profileUser.id));
    } else {
        params.set('filter', state.activeFeed);
    }

    const data = await apiFetch(`/api/posts?${params.toString()}`);
    state.posts = reset ? data.posts : [...state.posts, ...data.posts];
    state.hasNext = data.hasNext;
    renderFeed();
}

function renderFeed() {
    if (state.posts.length === 0) {
        els.feedContainer.innerHTML = '';
        els.loadMoreBtn.classList.add('hidden');
        els.emptyFeedState.classList.remove('hidden');
        els.emptyFeedState.textContent = state.activeFeed === 'following' && !state.currentUser
            ? 'Sign in and follow creators to see their posts here.'
            : 'No posts yet. Be the first to upload a photo or video!';
        return;
    }

    els.emptyFeedState.classList.add('hidden');
    els.feedContainer.innerHTML = state.posts.map(renderPostCard).join('');
    els.loadMoreBtn.classList.toggle('hidden', !state.hasNext);
}

function renderPostCard(post) {
    const isOwner = state.currentUser && state.currentUser.id === post.author.id;
    const activeReaction = REACTIONS.find(r => r.type === post.currentUserReaction);

    const reactionBadges = REACTIONS
        .filter(r => (post.reactionCounts?.[r.type] || 0) > 0)
        .map(r => `<span class="reaction-pill">${r.emoji} ${post.reactionCounts[r.type]}</span>`)
        .join('');

    const mediaHtml = post.mediaType === 'VIDEO'
        ? `<video controls preload="metadata" playsinline src="${escapeHtml(post.mediaUrl)}"></video>`
        : `<img src="${escapeHtml(post.mediaUrl)}" alt="Post media" loading="lazy" />`;

    const followButtonHtml = (!state.currentUser || state.currentUser.id !== post.author.id)
        ? `<button class="btn btn-sm ${post.author.following ? 'btn-secondary' : 'btn-primary'} follow-btn" data-user-id="${post.author.id}">
                ${post.author.following ? 'Following' : 'Follow'}
           </button>`
        : '';

    const deleteBtnHtml = isOwner
        ? `<button class="btn btn-sm btn-danger-ghost delete-post-btn" data-post-id="${post.id}">Delete</button>`
        : '';

    const avatarHtml = post.author.avatarUrl
        ? `<img src="${escapeHtml(post.author.avatarUrl)}" alt="${escapeHtml(post.author.displayName)}" />`
        : escapeHtml((post.author.displayName || post.author.username).slice(0, 2).toUpperCase());

    return `
        <article class="post-card" data-post-id="${post.id}">
            <div class="post-header">
                <button class="post-author-link" data-username="${escapeHtml(post.author.username)}">
                    <div class="avatar">${avatarHtml}</div>
                    <div class="post-author-meta">
                        <span class="user-display">${escapeHtml(post.author.displayName)}</span>
                        <span class="post-time">@${escapeHtml(post.author.username)} · ${formatTime(post.createdAt)}</span>
                    </div>
                </button>
                <div class="post-header-actions">
                    ${followButtonHtml}
                    ${deleteBtnHtml}
                </div>
            </div>

            ${post.caption ? `<p class="post-caption">${escapeHtml(post.caption)}</p>` : ''}

            <div class="post-media">${mediaHtml}</div>

            <div class="post-reactions-bar">
                <div class="reaction-badges" id="reaction-badges-${post.id}">
                    ${reactionBadges || '<span>No reactions yet</span>'}
                </div>
                <span id="comment-count-${post.id}">${post.commentCount} comments</span>
            </div>

            <div class="post-actions">
                <div class="reaction-wrapper">
                    <button class="action-btn ${activeReaction ? 'reacted' : ''} quick-like-btn" data-post-id="${post.id}" data-reaction="${activeReaction ? activeReaction.type : 'LIKE'}">
                        <span>${activeReaction ? activeReaction.emoji : '👍'}</span>
                        <span>${activeReaction ? activeReaction.label : 'Like'}</span>
                    </button>
                    <button class="action-btn picker-toggle-btn" data-post-id="${post.id}" title="Choose reaction">😊</button>
                    <div class="reaction-picker hidden" id="picker-${post.id}">
                        ${REACTIONS.map(r => `
                            <button
                                class="reaction-emoji-btn ${post.currentUserReaction === r.type ? 'active' : ''}"
                                data-post-id="${post.id}"
                                data-reaction="${r.type}"
                                title="${r.label}"
                            >${r.emoji}</button>
                        `).join('')}
                    </div>
                </div>
                <button class="action-btn toggle-comments-btn" data-post-id="${post.id}">
                    💬 Comments
                </button>
            </div>

            <div class="comments-section hidden" id="comments-${post.id}">
                <div class="comments-list" id="comments-list-${post.id}"></div>
                <form class="comment-form" data-post-id="${post.id}">
                    <input type="text" maxlength="1000" placeholder="Write a comment..." required />
                    <button type="submit" class="btn btn-primary btn-sm">Send</button>
                </form>
            </div>
        </article>
    `;
}

async function handleReaction(postId, reactionType) {
    if (!requireAuthOrPrompt()) return;
    try {
        const res = await apiFetch(`/api/posts/${postId}/reactions`, {
            method: 'POST',
            body: JSON.stringify({ type: reactionType })
        });

        const post = state.posts.find(p => p.id === postId);
        if (post) {
            post.reactionCounts = res.reactionCounts;
            post.totalReactions = res.totalReactions;
            post.currentUserReaction = res.currentUserReaction;
        }
        renderFeed();
    } catch (err) {
        showToast(err.message);
    }
}

async function loadComments(postId) {
    const section = document.getElementById(`comments-${postId}`);
    const listEl = document.getElementById(`comments-list-${postId}`);
    if (!section || !listEl) return;

    section.classList.remove('hidden');
    listEl.innerHTML = '<span class="user-handle">Loading comments...</span>';
    try {
        const comments = await apiFetch(`/api/posts/${postId}/comments`);
        renderCommentsList(postId, comments);
    } catch (err) {
        listEl.innerHTML = `<span class="form-error">${escapeHtml(err.message)}</span>`;
    }
}

function renderCommentsList(postId, comments) {
    const listEl = document.getElementById(`comments-list-${postId}`);
    if (!listEl) return;

    if (comments.length === 0) {
        listEl.innerHTML = '<span class="user-handle">No comments yet. Start the conversation!</span>';
        return;
    }

    listEl.innerHTML = comments.map(c => {
        const isOwner = state.currentUser && state.currentUser.id === c.author.id;
        const avatarHtml = c.author.avatarUrl
            ? `<img src="${escapeHtml(c.author.avatarUrl)}" alt="${escapeHtml(c.author.displayName)}" />`
            : escapeHtml((c.author.displayName || c.author.username).slice(0, 2).toUpperCase());

        return `
            <div class="comment-item" data-comment-id="${c.id}">
                <div class="avatar" style="width:32px;height:32px;font-size:0.78rem;">${avatarHtml}</div>
                <div class="comment-bubble">
                    <div class="comment-meta">
                        <span class="comment-author" data-username="${escapeHtml(c.author.username)}">${escapeHtml(c.author.displayName)} <span class="user-handle">@${escapeHtml(c.author.username)}</span></span>
                        <div>
                            <span class="user-handle">${formatTime(c.createdAt)}</span>
                            ${isOwner ? `<button class="btn-link delete-comment-btn" data-post-id="${postId}" data-comment-id="${c.id}" style="color:#fca5a5;margin-left:8px;">Delete</button>` : ''}
                        </div>
                    </div>
                    <p class="comment-text">${escapeHtml(c.content)}</p>
                </div>
            </div>
        `;
    }).join('');
}

async function handleToggleFollow(targetUserId) {
    if (!requireAuthOrPrompt()) return;
    try {
        const res = await apiFetch(`/api/users/${targetUserId}/follow`, { method: 'POST' });

        state.posts.forEach(p => {
            if (p.author.id === targetUserId) {
                p.author.following = res.following;
                p.author.followersCount = res.followersCount;
            }
        });

        if (state.profileUser && state.profileUser.id === targetUserId) {
            state.profileUser.following = res.following;
            state.profileUser.followersCount = res.followersCount;
            renderProfileBanner();
        }

        renderFeed();
        await Promise.all([loadSuggestedUsers(), refreshCurrentUser()]);
        showToast(res.following ? 'Following user' : 'Unfollowed user');
    } catch (err) {
        showToast(err.message);
    }
}

async function loadSuggestedUsers() {
    try {
        const users = await apiFetch('/api/users/suggested');
        renderUserList(els.suggestedUsersList, users);
    } catch {
        els.suggestedUsersList.innerHTML = '';
    }
}

function renderUserList(container, users) {
    const visible = users.filter(u => !state.currentUser || u.id !== state.currentUser.id);
    if (visible.length === 0) {
        container.innerHTML = '<span class="user-handle">No creators found yet.</span>';
        return;
    }

    container.innerHTML = visible.map(u => {
        const avatarHtml = u.avatarUrl
            ? `<img src="${escapeHtml(u.avatarUrl)}" alt="${escapeHtml(u.displayName)}" />`
            : escapeHtml((u.displayName || u.username).slice(0, 2).toUpperCase());

        return `
            <div class="user-row">
                <div class="user-row-info" data-username="${escapeHtml(u.username)}">
                    <div class="avatar">${avatarHtml}</div>
                    <div>
                        <div class="user-display">${escapeHtml(u.displayName)}</div>
                        <div class="user-handle">@${escapeHtml(u.username)}</div>
                    </div>
                </div>
                <button class="btn btn-sm ${u.following ? 'btn-secondary' : 'btn-primary'} follow-btn" data-user-id="${u.id}">
                    ${u.following ? 'Following' : 'Follow'}
                </button>
            </div>
        `;
    }).join('');
}

async function openProfile(username) {
    try {
        const user = await apiFetch(`/api/users/${encodeURIComponent(username)}`);
        state.profileUser = user;
        els.searchResultsDropdown.classList.add('hidden');
        renderProfileBanner();
        updateAuthUI();
        await loadFeed(true);
    } catch (err) {
        showToast(err.message);
    }
}

function renderProfileBanner() {
    const u = state.profileUser;
    if (!u) {
        els.profileView.classList.add('hidden');
        return;
    }

    els.profileView.classList.remove('hidden');
    renderAvatar(els.profileAvatar, u);
    els.profileDisplayName.textContent = u.displayName;
    els.profileUsername.textContent = `@${u.username}`;
    els.profileBio.textContent = u.bio || 'No bio yet.';
    els.profilePostsCount.textContent = u.postsCount;
    els.profileFollowersCount.textContent = u.followersCount;
    els.profileFollowingCount.textContent = u.followingCount;

    const isSelf = state.currentUser && state.currentUser.id === u.id;
    els.editProfileBtn.classList.toggle('hidden', !isSelf);
    els.profileFollowBtn.classList.toggle('hidden', isSelf);
    if (!isSelf) {
        els.profileFollowBtn.textContent = u.following ? 'Following' : 'Follow';
        els.profileFollowBtn.className = `btn btn-sm ${u.following ? 'btn-secondary' : 'btn-primary'}`;
    }
}

function exitProfileView() {
    state.profileUser = null;
    els.profileView.classList.add('hidden');
    updateAuthUI();
    loadFeed(true);
}

// Event Listeners
document.querySelectorAll('[data-close-modal]').forEach(btn => {
    btn.addEventListener('click', () => closeModal(btn.dataset.closeModal));
});

document.querySelectorAll('.auth-tab').forEach(tab => {
    tab.addEventListener('click', () => {
        document.querySelectorAll('.auth-tab').forEach(t => t.classList.remove('active'));
        tab.classList.add('active');
        const mode = tab.dataset.authTab;
        els.loginForm.classList.toggle('hidden', mode !== 'login');
        els.registerForm.classList.toggle('hidden', mode !== 'register');
    });
});

document.querySelectorAll('.nav-item').forEach(btn => {
    btn.addEventListener('click', () => {
        document.querySelectorAll('.nav-item').forEach(n => n.classList.remove('active'));
        btn.classList.add('active');
        state.activeFeed = btn.dataset.feed;
        state.profileUser = null;
        els.profileView.classList.add('hidden');
        updateAuthUI();
        loadFeed(true);
    });
});

els.brandHomeBtn.addEventListener('click', (e) => {
    e.preventDefault();
    exitProfileView();
});
els.backToFeedBtn.addEventListener('click', exitProfileView);
els.openAuthBtn.addEventListener('click', () => openModal('authModal'));
els.openComposerBtn.addEventListener('click', () => openModal('composerModal'));
els.inlineComposerTrigger.addEventListener('click', () => openModal('composerModal'));
els.myProfileBtn.addEventListener('click', () => {
    if (state.currentUser) openProfile(state.currentUser.username);
});
els.logoutBtn.addEventListener('click', () => {
    clearSession();
    loadFeed(true);
    loadSuggestedUsers();
    showToast('Signed out');
});

els.loginForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    els.loginError.classList.add('hidden');
    try {
        const res = await apiFetch('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                identifier: document.getElementById('loginIdentifier').value,
                password: document.getElementById('loginPassword').value
            })
        });
        setSession(res.token, res.user);
        closeModal('authModal');
        els.loginForm.reset();
        await Promise.all([loadFeed(true), loadSuggestedUsers()]);
        showToast(`Welcome back, ${res.user.displayName}!`);
    } catch (err) {
        els.loginError.textContent = err.message;
        els.loginError.classList.remove('hidden');
    }
});

els.registerForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    els.registerError.classList.add('hidden');
    try {
        const res = await apiFetch('/api/auth/register', {
            method: 'POST',
            body: JSON.stringify({
                displayName: document.getElementById('regDisplayName').value,
                username: document.getElementById('regUsername').value,
                email: document.getElementById('regEmail').value,
                password: document.getElementById('regPassword').value
            })
        });
        setSession(res.token, res.user);
        closeModal('authModal');
        els.registerForm.reset();
        await Promise.all([loadFeed(true), loadSuggestedUsers()]);
        showToast(`Account created! Welcome @${res.user.username}`);
    } catch (err) {
        els.registerError.textContent = err.message;
        els.registerError.classList.remove('hidden');
    }
});

// Media upload preview
function handleFileSelection(file) {
    if (!file) return;
    const url = URL.createObjectURL(file);
    els.dropzonePlaceholder.classList.add('hidden');
    els.mediaPreviewContainer.classList.remove('hidden');

    if (file.type.startsWith('video/')) {
        els.mediaPreviewContainer.innerHTML = `<video src="${url}" controls muted></video>`;
    } else {
        els.mediaPreviewContainer.innerHTML = `<img src="${url}" alt="Selected media preview" />`;
    }
}

els.mediaFileInput.addEventListener('change', () => {
    handleFileSelection(els.mediaFileInput.files[0]);
});

els.mediaDropzone.addEventListener('dragover', (e) => {
    e.preventDefault();
    els.mediaDropzone.classList.add('dragover');
});

els.mediaDropzone.addEventListener('dragleave', () => {
    els.mediaDropzone.classList.remove('dragover');
});

els.mediaDropzone.addEventListener('drop', (e) => {
    e.preventDefault();
    els.mediaDropzone.classList.remove('dragover');
    if (e.dataTransfer.files.length > 0) {
        els.mediaFileInput.files = e.dataTransfer.files;
        handleFileSelection(e.dataTransfer.files[0]);
    }
});

els.composerForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    els.composerError.classList.add('hidden');
    const file = els.mediaFileInput.files[0];
    if (!file) {
        els.composerError.textContent = 'Please select a photo or video to upload.';
        els.composerError.classList.remove('hidden');
        return;
    }

    const formData = new FormData();
    formData.append('file', file);
    formData.append('caption', els.postCaptionInput.value);

    els.publishPostBtn.disabled = true;
    els.publishPostBtn.textContent = 'Uploading...';
    try {
        await apiFetch('/api/posts', { method: 'POST', body: formData });
        closeModal('composerModal');
        els.composerForm.reset();
        els.dropzonePlaceholder.classList.remove('hidden');
        els.mediaPreviewContainer.classList.add('hidden');
        els.mediaPreviewContainer.innerHTML = '';
        await Promise.all([loadFeed(true), refreshCurrentUser()]);
        showToast('Post published!');
    } catch (err) {
        els.composerError.textContent = err.message;
        els.composerError.classList.remove('hidden');
    } finally {
        els.publishPostBtn.disabled = false;
        els.publishPostBtn.textContent = 'Publish Post';
    }
});

// Profile edit & follow list
els.editProfileBtn.addEventListener('click', () => {
    if (!state.currentUser) return;
    els.editDisplayNameInput.value = state.currentUser.displayName;
    els.editBioInput.value = state.currentUser.bio || '';
    els.editAvatarInput.value = '';
    openModal('editProfileModal');
});

els.editProfileForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    els.editProfileError.classList.add('hidden');
    const formData = new FormData();
    formData.append('displayName', els.editDisplayNameInput.value);
    formData.append('bio', els.editBioInput.value);
    if (els.editAvatarInput.files[0]) {
        formData.append('avatar', els.editAvatarInput.files[0]);
    }

    try {
        const updated = await apiFetch('/api/users/me', { method: 'PUT', body: formData });
        state.currentUser = updated;
        if (state.profileUser && state.profileUser.id === updated.id) {
            state.profileUser = updated;
            renderProfileBanner();
        }
        updateAuthUI();
        closeModal('editProfileModal');
        await loadFeed(true);
        showToast('Profile updated');
    } catch (err) {
        els.editProfileError.textContent = err.message;
        els.editProfileError.classList.remove('hidden');
    }
});

els.profileFollowBtn.addEventListener('click', () => {
    if (state.profileUser) handleToggleFollow(state.profileUser.id);
});

els.profileFollowersBtn.addEventListener('click', async () => {
    if (!state.profileUser) return;
    els.followListTitle.textContent = 'Followers';
    openModal('followListModal');
    const list = await apiFetch(`/api/users/${state.profileUser.id}/followers`);
    renderUserList(els.followListBody, list);
});

els.profileFollowingBtn.addEventListener('click', async () => {
    if (!state.profileUser) return;
    els.followListTitle.textContent = 'Following';
    openModal('followListModal');
    const list = await apiFetch(`/api/users/${state.profileUser.id}/following`);
    renderUserList(els.followListBody, list);
});

// Delegated feed & sidebar events
els.feedContainer.addEventListener('mouseover', (e) => {
    const wrapper = e.target.closest('.reaction-wrapper');
    if (wrapper) {
        const picker = wrapper.querySelector('.reaction-picker');
        if (picker) picker.classList.remove('hidden');
    }
});

els.feedContainer.addEventListener('mouseout', (e) => {
    const wrapper = e.target.closest('.reaction-wrapper');
    if (wrapper && !wrapper.contains(e.relatedTarget)) {
        const picker = wrapper.querySelector('.reaction-picker');
        if (picker) picker.classList.add('hidden');
    }
});

document.body.addEventListener('click', async (e) => {
    const emojiBtn = e.target.closest('.reaction-emoji-btn');
    if (emojiBtn) {
        await handleReaction(Number(emojiBtn.dataset.postId), emojiBtn.dataset.reaction);
        return;
    }

    const pickerToggleBtn = e.target.closest('.picker-toggle-btn');
    if (pickerToggleBtn) {
        const picker = document.getElementById(`picker-${pickerToggleBtn.dataset.postId}`);
        if (picker) picker.classList.toggle('hidden');
        return;
    }

    const likeBtn = e.target.closest('.quick-like-btn');
    if (likeBtn) {
        await handleReaction(Number(likeBtn.dataset.postId), likeBtn.dataset.reaction);
        return;
    }

    const toggleCommentsBtn = e.target.closest('.toggle-comments-btn');
    if (toggleCommentsBtn) {
        const postId = Number(toggleCommentsBtn.dataset.postId);
        const section = document.getElementById(`comments-${postId}`);
        if (section.classList.contains('hidden')) {
            await loadComments(postId);
        } else {
            section.classList.add('hidden');
        }
        return;
    }

    const deletePostBtn = e.target.closest('.delete-post-btn');
    if (deletePostBtn) {
        const postId = Number(deletePostBtn.dataset.postId);
        try {
            await apiFetch(`/api/posts/${postId}`, { method: 'DELETE' });
            state.posts = state.posts.filter(p => p.id !== postId);
            renderFeed();
            await refreshCurrentUser();
            showToast('Post deleted');
        } catch (err) {
            showToast(err.message);
        }
        return;
    }

    const deleteCommentBtn = e.target.closest('.delete-comment-btn');
    if (deleteCommentBtn) {
        const commentId = Number(deleteCommentBtn.dataset.commentId);
        const postId = Number(deleteCommentBtn.dataset.postId);
        try {
            await apiFetch(`/api/comments/${commentId}`, { method: 'DELETE' });
            const post = state.posts.find(p => p.id === postId);
            if (post && post.commentCount > 0) post.commentCount -= 1;
            const countEl = document.getElementById(`comment-count-${postId}`);
            if (countEl && post) countEl.textContent = `${post.commentCount} comments`;
            await loadComments(postId);
        } catch (err) {
            showToast(err.message);
        }
        return;
    }

    const followBtn = e.target.closest('.follow-btn');
    if (followBtn) {
        await handleToggleFollow(Number(followBtn.dataset.userId));
        return;
    }

    const profileTrigger = e.target.closest('[data-username]');
    if (profileTrigger) {
        closeModal('followListModal');
        await openProfile(profileTrigger.dataset.username);
    }
});

els.feedContainer.addEventListener('submit', async (e) => {
    const form = e.target.closest('.comment-form');
    if (!form) return;
    e.preventDefault();
    if (!requireAuthOrPrompt()) return;

    const postId = Number(form.dataset.postId);
    const input = form.querySelector('input');
    const content = input.value.trim();
    if (!content) return;

    try {
        await apiFetch(`/api/posts/${postId}/comments`, {
            method: 'POST',
            body: JSON.stringify({ content })
        });
        input.value = '';
        const post = state.posts.find(p => p.id === postId);
        if (post) post.commentCount += 1;
        const countEl = document.getElementById(`comment-count-${postId}`);
        if (countEl && post) countEl.textContent = `${post.commentCount} comments`;
        await loadComments(postId);
    } catch (err) {
        showToast(err.message);
    }
});

els.loadMoreBtn.addEventListener('click', () => {
    state.page += 1;
    loadFeed(false);
});

els.refreshSuggestedBtn.addEventListener('click', loadSuggestedUsers);

let searchTimer = null;
els.userSearchInput.addEventListener('input', () => {
    clearTimeout(searchTimer);
    const q = els.userSearchInput.value.trim();
    if (!q) {
        els.searchResultsDropdown.classList.add('hidden');
        return;
    }
    searchTimer = setTimeout(async () => {
        try {
            const users = await apiFetch(`/api/users/search?q=${encodeURIComponent(q)}`);
            els.searchResultsDropdown.classList.remove('hidden');
            renderUserList(els.searchResultsDropdown, users);
        } catch {
            els.searchResultsDropdown.classList.add('hidden');
        }
    }, 220);
});

document.addEventListener('click', (e) => {
    if (!e.target.closest('.search-box')) {
        els.searchResultsDropdown.classList.add('hidden');
    }
});

// Boot
(async function init() {
    await refreshCurrentUser();
    updateAuthUI();
    await Promise.all([loadFeed(true), loadSuggestedUsers()]);
})();
