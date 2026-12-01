package com.souki.game.adventure.gui.challenge

import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Container
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 07/04/2017.
 */
class ChallengeSlidingPuzzle : ChallengeUI() {

    companion object {
        private const val KEY_PUZZLE_STATE = "PUZZLE_STATE"
        private const val KEY_IS_RESOLVED = "IS_RESOLVED"
    }

    private lateinit var mGroup: WidgetGroup
    private var mSize = 3
    private var mImgSizeInPx = 0
    private var mTotalSizeInPx = 0

    // Nullable with no initialiser written after createPuzzle can be reached from the constructor: same
    // reason as the lateinit fields in the other panels.
    private var mPuzzleState: Array<IntArray>? = null
    private var mImageFile: String? = null
    private lateinit var mCompletedImage: Image
    private lateinit var mEasyImg: Image
    private lateinit var mHardImg: Image
    private var mIsResolved = false
    private var mEasyMode = false
    private lateinit var mButtonEasy: Table
    private lateinit var mButtonHard: Table
    private lateinit var mEasyDisableDrawable: TextureRegionDrawable
    private lateinit var mEasyEnabledDrawable: TextureRegionDrawable
    private lateinit var mHardDisableDrawable: TextureRegionDrawable
    private lateinit var mHardEnabledDrawable: TextureRegionDrawable

    private val mClickListener : ClickListener = object : ClickListener() {
        private var mPointer = -1
        private var mActor: Actor? = null
        private var mOriginActorRow = 0
        private var mOriginActorCol = 0
        private var mLastX = 0f
        private var mLastY = 0f

        override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
            if (mPointer == -1) {
                // The Java required `instanceof Container` but then used the plain Actor reference.
                val actor = mGroup.hit(x, y, true)
                if (actor == null || actor !is Container<*>) return false
                mActor = actor
                mPointer = pointer
                mLastX = x
                mLastY = y
                mOriginActorCol = xToGridCol(actor.getX())
                mOriginActorRow = yToGridRow(actor.getY() + actor.getHeight())
                return true
            }
            return false
        }

        override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
            if (pointer == mPointer) {
                mPointer = -1
                val actor = mActor!!
                val state = mPuzzleState!!
                val finalX = ((actor.getX() + actor.getWidth() / 2) / mImgSizeInPx).toInt() * mImgSizeInPx
                val finalY = ((actor.getY() + actor.getHeight() / 2) / mImgSizeInPx).toInt() * mImgSizeInPx
                actor.moveBy(finalX - actor.getX(), finalY - actor.getY())

                val newCol = xToGridCol(actor.getX())
                val newRow = yToGridRow(actor.getY() + actor.getHeight())
                val cell = state[mOriginActorRow][mOriginActorCol]
                state[mOriginActorRow][mOriginActorCol] = state[newRow][newCol]
                state[newRow][newCol] = cell
                mActor = null
                checkPuzzleResolution()
                saveInPersistence()
            }
        }

        override fun touchDragged(event: InputEvent?, x: Float, y: Float, pointer: Int) {
            if (pointer != mPointer) return
            val actor = mActor!!
            val dx = x - mLastX
            val dy = y - mLastY
            mLastY = y
            mLastX = x
            val targetX = actor.getX() + (if (dx >= 0) actor.getWidth() else 0f) + dx
            val targetY = actor.getY() + (if (dy >= 0) actor.getHeight() else 0f) + dy
            if (canMoveToY(mOriginActorRow, mOriginActorCol, targetY)) {
                actor.moveBy(0f, dy)
            } else if (canMoveToX(mOriginActorRow, mOriginActorCol, targetX)) {
                actor.moveBy(dx, 0f)
            }
        }
    }

    override fun createView() {
        mGroup = WidgetGroup()
        val levelsLayout = Table()
        mContent.top().add(levelsLayout)
        mContent.row()

        mButtonEasy = Table()
        mButtonEasy.setBackground(NinePatchDrawable(GenericUI.getInstance().getSkin().getPatch("bg")))
        mButtonEasy.setColor(GenericUI.getInstance().getSkin().getColor("background-color-3"))
        mButtonEasy.setSize(32f, 32f)
        mEasyDisableDrawable =
            TextureRegionDrawable(GenericUI.getInstance().getTextureAtlas().findRegion("level1_disabled"))
        mEasyEnabledDrawable =
            TextureRegionDrawable(GenericUI.getInstance().getTextureAtlas().findRegion("level1"))
        mEasyImg = Image(mEasyDisableDrawable)
        mEasyImg.setSize(32f, 32f)
        mButtonEasy.add(mEasyImg)
        levelsLayout.add(mButtonEasy)
        mButtonEasy.addListener(object : InputListener() {
            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                mEasyMode = true
                mPuzzleState = null
                mEasyImg.setDrawable(mEasyEnabledDrawable)
                mHardImg.setDrawable(mHardDisableDrawable)
                mButtonEasy.setColor(GenericUI.getInstance().getSkin().getColor("background-color-2"))
                mButtonHard.setColor(GenericUI.getInstance().getSkin().getColor("background-color-3"))
                createPuzzle()
            }

            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean = true
        })
        mButtonHard = Table()
        mButtonHard.setBackground(NinePatchDrawable(GenericUI.getInstance().getSkin().getPatch("bg")))
        mButtonHard.setColor(GenericUI.getInstance().getSkin().getColor("background-color-2"))
        mButtonHard.setSize(32f, 32f)
        mHardDisableDrawable =
            TextureRegionDrawable(GenericUI.getInstance().getTextureAtlas().findRegion("level2_disabled"))
        mHardEnabledDrawable =
            TextureRegionDrawable(GenericUI.getInstance().getTextureAtlas().findRegion("level2"))
        mHardImg = Image(mHardEnabledDrawable)
        mHardImg.setSize(32f, 32f)
        mButtonHard.add(mHardImg)
        levelsLayout.add(mButtonHard)
        mButtonHard.addListener(object : InputListener() {
            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                mEasyMode = false
                mPuzzleState = null
                mEasyImg.setDrawable(mEasyDisableDrawable)
                mHardImg.setDrawable(mHardEnabledDrawable)
                mButtonHard.setColor(GenericUI.getInstance().getSkin().getColor("background-color-2"))
                mButtonEasy.setColor(GenericUI.getInstance().getSkin().getColor("background-color-3"))
                createPuzzle()
            }

            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean = true
        })

        mContent.align(Align.center)
        mContent.top().add(mGroup).pad(10f).expand().fill().center()
    }

    override fun layoutView() {
        mTotalSizeInPx = Math.min(mGroup.getWidth(), mGroup.getHeight()).toInt()
        createPuzzle()
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val mapName = mInteractionChallenge!!.getMap()!!.mapName
        val entityId = mInteractionChallenge!!.getId()

        val puzzleState = aGameSession.get<SessionValue.GridValue>(mapName, entityId, KEY_PUZZLE_STATE)
        if (puzzleState != null) {
            mPuzzleState = puzzleState.toGrid()
        }
        if (aGameSession.get<SessionValue.BoolValue>(mapName, entityId, KEY_IS_RESOLVED)?.value == true) {
            mIsResolved = true
        }
        createPuzzle()
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        val mapName = mInteractionChallenge!!.getMap()!!.mapName
        val entityId = mInteractionChallenge!!.getId()!!
        // GridValue replaces the raw int[][] the old gdx writer preserved by class name. The explicit
        // NullValue is what the Java stored for an unsolved-and-unbuilt board (its Any-taking put mapped
        // null to NullValue), and restore relies on reading it back as null to leave mPuzzleState alone —
        // writing an *empty* grid instead would make the restore set mSize to 0 and divide by it.
        val board = mPuzzleState
        aGameSession.put(
            mapName,
            entityId,
            KEY_PUZZLE_STATE,
            if (board != null) SessionValue.GridValue(board) else SessionValue.NullValue,
        )
        aGameSession.put(mapName, entityId, KEY_IS_RESOLVED, SessionValue.BoolValue(mIsResolved))
        return aGameSession
    }

    override fun setProperties(aProperties: Map<String, Any?>?) {

        if (aProperties != null && aProperties.containsKey("size")) {
            mSize = (aProperties["size"] as Float).toInt()
        }
        if (aProperties != null && aProperties.containsKey("image")) {
            mImageFile = aProperties["image"] as String
        }
        createPuzzle()
    }

    private fun randInRange(min: Int, max: Int): Int = min + (Math.random() * (max - min + 1)).toInt()

    private fun shuffle2() {
        val state = mPuzzleState!!
        var nb_permutations: Int
        val tab = IntArray(mSize * mSize)
        val tmp_tab = IntArray(mSize * mSize)
        var parite: Int

        do {
            nb_permutations = 0
            // Initialise le tableau
            for (i in tab.indices) {
                tab[i] = i
            }
            // Generation aleatoire
            for (i in tab.indices) {
                val x = randInRange(i, tab.size - 1 - i)
                val tmp = tab[i]
                tab[i] = tab[x]
                tab[x] = tmp
            }
            // chercher la parite
            var i = 0
            while (tab[i] != 0) i++

            parite = (mSize - 1) + (mSize - 1) - (i / mSize + i % mSize)
            // copie du tableau pour comptage
            System.arraycopy(tab, 0, tmp_tab, 0, tab.size)
            // On positionne 0 en fin
            if (i < mSize * mSize - 1) {
                val tmp = tmp_tab[mSize * mSize - 1]
                tmp_tab[mSize * mSize - 1] = tmp_tab[i]
                tmp_tab[i] = tmp
                nb_permutations++
            }
            // comptage des permutations restantes
            i = mSize * mSize - 1
            while (i > 0) {
                if (tmp_tab[i - 1] < i) {
                    var n = i - 1
                    while (n >= 0) {
                        if (tmp_tab[n] == i) {
                            val tmp = tmp_tab[n]
                            tmp_tab[n] = tmp_tab[i - 1]
                            tmp_tab[i - 1] = tmp
                            nb_permutations++
                        }
                        n--
                    }
                }
                i--
            }
            // XOR on Ints, as the Java wrote it: the board is only accepted when the parity of the
            // permutation matches the parity of the blank's taxicab distance.
        } while (((nb_permutations % 2) xor (parite % 2)) != 0)

        for (i in 0 until mSize) {
            for (j in 0 until mSize) {
                val idxInTab = mSize * mSize - 1 - (i * mSize + j)
                state[i][j] = tab[idxInTab]
            }
        }
    }

    private fun shuffle() {
        val state = mPuzzleState!!
        var col = 0
        var row = 0
        for (i in 0 until mSize) {
            for (j in 0 until mSize) {
                if (state[i][j] == 0) {
                    col = j
                    row = i
                    // The break only lefts the inner loop in the Java too, so the outer one keeps
                    // scanning and the *last* zero found wins. Reproduced literally.
                    break
                }
            }
        }
        var slide = 0
        var tmp = 0
        var iter = 0
        while (iter < 30) {
            var rand = Math.round(Math.random() * 3).toInt()
            // lastMove is re-declared every iteration in the Java, so the "don't undo the last move"
            // guard never actually worked across iterations. Reproduced, not fixed.
            var lastMove = -1
            if (iter == 10 && tmp < mSize) {
                rand = tmp
                slide++
                if (slide == mSize - 1) {
                    tmp++
                    slide = 0
                }
                iter--
            }
            when (rand) {
                0 -> // left
                    if (col > 1 && lastMove != 1) {
                        state[row][col] = state[row][col - 1]
                        state[row][col - 1] = 0
                        col -= 1
                        lastMove = rand
                    } else {
                        iter--
                    }

                1 -> // right
                    if (col < mSize - 1 && lastMove != 0) {
                        state[row][col] = state[row][col + 1]
                        state[row][col + 1] = 0
                        col += 1
                        lastMove = rand
                    } else {
                        iter--
                    }

                2 -> // top
                    if (row > 1 && lastMove != 3) {
                        state[row][col] = state[row - 1][col]
                        state[row - 1][col] = 0
                        row -= 1
                        lastMove = rand
                    } else {
                        iter--
                    }

                3 -> // bottom
                    if (row < mSize - 1 && lastMove != 2) {
                        state[row][col] = state[row + 1][col]
                        state[row + 1][col] = 0
                        row += 1
                        lastMove = rand
                    } else {
                        iter--
                    }
            }
            iter++
        }
    }

    private fun createPuzzle() {
        val imageFile = mImageFile ?: return
        if (mTotalSizeInPx == 0) return

        AssetsUtility.loadTextureAsset(imageFile)
        val region = AssetsUtility.getTextureAsset(imageFile)
        mCompletedImage = Image(region)
        mCompletedImage.setSize(mTotalSizeInPx.toFloat(), mTotalSizeInPx.toFloat())
        mCompletedImage.setScaling(Scaling.fit)
        mCompletedImage.setAlign(Align.top)

        val existing = mPuzzleState
        if (existing != null) {
            mSize = existing.size
        } else {
            val state = Array(mSize) { IntArray(mSize) }
            mPuzzleState = state
            for (i in 0 until mSize) {
                for (j in 0 until mSize) {
                    state[i][j] = i * mSize + j
                }
            }
            if (mEasyMode) shuffle() else shuffle2()
        }
        mGroup.clear()
        mImgSizeInPx = mTotalSizeInPx / mSize

        if (mIsResolved) {
            mGroup.addActor(mCompletedImage)
        } else {
            val state = mPuzzleState!!
            // !! : getTextureAsset returns null when the file is missing, and the Java's first real
            // dereference of it is right here (Image(null) only stores a null drawable). An unresolved
            // puzzle with a missing image file threw on this line and still does — note that a *resolved*
            // puzzle takes the other branch and never notices.
            val originalImgSplitSizeX = region!!.getWidth() / mSize
            val originalImgSplitSizeY = region.getHeight() / mSize
            val initRegions = TextureRegion.split(region, originalImgSplitSizeX, originalImgSplitSizeY)
            for (i in 0 until mSize) {
                for (j in 0 until mSize) {
                    if (state[i][j] == 0) {
                        continue
                    }
                    val row = numToGridRow(state[i][j])
                    val col = numToGridCol(state[i][j])
                    val img = Image(initRegions[row][col])
                    img.setTouchable(Touchable.disabled)
                    val cell = Container<Image>()
                    cell.setBackground(GenericUI.getInstance().getSkin().getDrawable("bg"))
                    cell.setTouchable(Touchable.enabled)
                    cell.setColor(GenericUI.getInstance().getSkin().getColor("background-color-2"))
                    mGroup.addActor(cell)
                    cell.setSize(mImgSizeInPx.toFloat(), mImgSizeInPx.toFloat())
                    img.setSize(mImgSizeInPx - 1f, mImgSizeInPx - 1f)
                    img.setScaling(Scaling.fit)
                    img.setAlign(Align.top)
                    cell.pad(0.5f)
                    cell.setActor(img)
                    cell.setPosition(
                        (j * mImgSizeInPx).toFloat(),
                        ((mSize - i - 1) * mImgSizeInPx).toFloat(),
                    )
                }
            }

            mGroup.addListener(mClickListener)
        }
    }

    private fun numToGridRow(aNum: Int): Int = aNum / mSize

    private fun numToGridCol(aNum: Int): Int = aNum - (aNum / mSize) * mSize

    private fun yToGridRow(y: Float): Int =
        if (y < 0) 0 else Math.min((mSize - 1).toFloat(), ((mTotalSizeInPx - y) / mImgSizeInPx)).toInt()

    private fun xToGridCol(x: Float): Int =
        if (x < 0) 0 else Math.min((mSize - 1).toFloat(), x / mImgSizeInPx).toInt()

    private fun canMoveToX(row: Int, col: Int, x: Float): Boolean {
        if (x < 0 || x > mTotalSizeInPx) return false
        val newCol = xToGridCol(x)
        return col < mSize && mPuzzleState!![row][newCol] == 0
    }

    private fun canMoveToY(row: Int, col: Int, y: Float): Boolean {
        if (y < 0 || y > mTotalSizeInPx) return false
        val newRow = yToGridRow(y)
        return row < mSize && mPuzzleState!![newRow][col] == 0
    }

    override fun release() {
        val imageFile = mImageFile
        if (imageFile != null) AssetsUtility.unloadAsset(imageFile)
        super.release()
    }

    private fun checkPuzzleResolution() {
        val state = mPuzzleState!!
        var lastState = -1
        for (i in 0 until mSize) {
            for (j in 0 until mSize) {
                if (state[i][j] < lastState) {
                    return
                }
                lastState = state[i][j]
            }
        }
        mIsResolved = true
        mGroup.removeListener(mClickListener)
        mGroup.clear()
        mGroup.addActor(mCompletedImage)
        challengeCompleted()
    }
}
