package com.imsx3d.classy.ui.screen.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.*

@Composable internal fun CourseEditorPage(title: String,onBack: () -> Unit,onSave: () -> Unit,saveEnabled: Boolean,
    busy: Boolean,showSave: Boolean,list: LazyListState=rememberLazyListState(),snackbar: SnackbarHostState?=null,
    content: LazyListScope.() -> Unit) {
    val header=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()+classyEditorToolbarHeight()
    Box(Modifier.fillMaxSize().background(ClassyTheme.colors.page).navigationBarsPadding().imePadding(),contentAlignment=Alignment.TopCenter) {
        Box(Modifier.widthIn(max=600.dp).fillMaxSize()) {
            LazyColumn(Modifier.padding(top=header).fillMaxSize().clipToBounds().testTag("course-editor-list"),state=list,contentPadding=PaddingValues(start=16.dp,end=16.dp,top=16.dp,bottom=24.dp),
                verticalArrangement=Arrangement.spacedBy(16.dp),content=content)
            ClassyPageHeader(title,ClassyPageHeaderKind.Editor,1f,onBack=onBack,editorBackEnabled=!busy,
                scrolled={list.firstVisibleItemIndex>0 || list.firstVisibleItemScrollOffset>0},actions=if (showSave) listOf({
                ClassyEditorAction(stringResource(R.string.u13_save),onClick=onSave,enabled=saveEnabled,busy=busy)
            }) else emptyList())
            if(snackbar!=null) SnackbarHost(snackbar,Modifier.align(Alignment.BottomCenter).padding(16.dp))
        }
    }
}
