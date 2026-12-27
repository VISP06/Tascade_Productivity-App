package com.example.tascade.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.tascade.navigation.AppRoutes
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme

@Preview
@Composable
fun MainBottomBar(
    modifier: Modifier = Modifier,
    navController: NavHostController
){
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(TascadeTheme.colors.highlight)
            .navigationBarsPadding()
            .height(80.dp)
            .border(width = 3.dp, color = TascadeTheme.colors.border)

    ){
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ){
            AnimatedContent(
                targetState = (currentRoute == AppRoutes.TASKS),

            ){ isActive->
                if(isActive){
                    TaskIconFocused()
                }else{
                    TaskIconDefault(onTaskClick={navController.navigate(AppRoutes.TASKS){
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }

                        // RULE 2: No Clones
                        launchSingleTop = true

                        // RULE 3: Remember My Place
                        restoreState = true

                    } })
                }
            }
            AnimatedContent(
                targetState = (currentRoute == AppRoutes.POMODORO)
            ) { isActive->
                if(isActive){
                    TimerIconFocused()
                }else{
                    TimerIconDefault(onTimerClick = {navController.navigate(AppRoutes.POMODORO){
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }

                        // RULE 2: No Clones
                        launchSingleTop = true

                        // RULE 3: Remember My Place
                        restoreState = true
                    } })
                }

            }
            AnimatedContent(
                targetState = (currentRoute == AppRoutes.NOTES)
            ) { isActive->
                if(isActive){
                    NotesIconFocused()
                }else{
                    NotesIconDefault(onNotesClick = {navController.navigate(AppRoutes.NOTES){
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }

                        // RULE 2: No Clones
                        launchSingleTop = true

                        // RULE 3: Remember My Place
                        restoreState = true
                    } })
                }
            }
            AnimatedContent(
                targetState = (currentRoute == AppRoutes.PROFILE)
            ) { isActive ->
                if (isActive) {
                    ProfileIconFocused()
                } else {
                    ProfileIconDefault(onProfileClick = {
                        navController.navigate(AppRoutes.PROFILE) {
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    })
                }
            }
        }

    }
}

@Preview
@Composable
fun TaskIconFocused(modifier:Modifier = Modifier) {

    Box(
        modifier
            .height(80.dp)
            .clip(shape = RectangleShape)
            .background(TascadeTheme.colors.border)
            .aspectRatio(1f)
    ) {
        Box(

            Modifier
                .fillMaxSize()
                .offset(x = (-4).dp, y = (-4).dp)
                .background(color = TascadeTheme.colors.secondary, shape = RectangleShape)
                .border(2.dp, color = TascadeTheme.colors.border),
            contentAlignment = Alignment.Center

        ){
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ){
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = TascadeTheme.colors.onPrimary
                )
                Text(
                    text = "TASKS",
                    color = TascadeTheme.colors.onPrimary,
                    style = androidx.compose.ui.text.TextStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = BebasNeue
                    )
                )
            }
        }
    }
}

@Composable
fun TimerIconFocused(modifier: Modifier = Modifier) {

    Box(
        modifier = modifier
            .height(80.dp)
            .clip(shape = RectangleShape)
            .aspectRatio(1f) //helps in making the square shape
            .background(TascadeTheme.colors.border)
            
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = (-4).dp, y = (-4).dp)
                .background(TascadeTheme.colors.secondary)
                .border(width = 3.dp, color = TascadeTheme.colors.border),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = TascadeTheme.colors.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "TIMER",
                    color = TascadeTheme.colors.onPrimary,
                    style = androidx.compose.ui.text.TextStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = BebasNeue
                    )
                )
            }
        }
    }
}

@Composable
fun TimerIconDefault(modifier: Modifier = Modifier,onTimerClick:()->Unit){
    Box(
        modifier = modifier
            .height(80.dp)
            .aspectRatio(1f)
            .background(color = TascadeTheme.colors.highlight)
            .clickable(
                onClick = {
                    onTimerClick()
                }
            )
        ,contentAlignment = Alignment.Center
    ){
        Column(horizontalAlignment = Alignment.CenterHorizontally){
            Icon(
                imageVector = Icons.Default.Timer,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = TascadeTheme.colors.onHighlight
            )
            Text(
                text = "Timer",
                color = TascadeTheme.colors.onHighlight,
                style = androidx.compose.ui.text.TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontFamily = BebasNeue,
                    fontSize = 12.sp
                )
            )
        }
    }
}

@Composable
fun TaskIconDefault(modifier: Modifier = Modifier, onTaskClick:()->Unit){
    Box(
        modifier = modifier
            .height(80.dp)
            .aspectRatio(1f)
            .background(color = TascadeTheme.colors.highlight)
            .clickable(
                onClick = {
                    onTaskClick()
                }
            ),
        contentAlignment = Alignment.Center
    ){
        Column(horizontalAlignment = Alignment.CenterHorizontally){
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = TascadeTheme.colors.onHighlight
            )
            Text(
                text = "TASKS",
                color = TascadeTheme.colors.onHighlight,
                style = androidx.compose.ui.text.TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontFamily = BebasNeue,
                    fontSize = 12.sp
                )
            )
        }
    }
}

@Composable
fun NotesIconFocused(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(80.dp)
            .clip(shape = RectangleShape)
            .aspectRatio(1f)
            .background(TascadeTheme.colors.border)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = (-4).dp, y = (-4).dp)
                .background(TascadeTheme.colors.secondary)
                .border(width = 3.dp, color = TascadeTheme.colors.border),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = TascadeTheme.colors.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "NOTES",
                    color = TascadeTheme.colors.onPrimary,
                    style = androidx.compose.ui.text.TextStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = BebasNeue
                    )
                )
            }
        }
    }
}

@Composable
fun NotesIconDefault(modifier: Modifier = Modifier, onNotesClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(80.dp)
            .aspectRatio(1f)
            .background(color = TascadeTheme.colors.highlight)
            .clickable(
                onClick = {
                    onNotesClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = TascadeTheme.colors.onHighlight
            )
            Text(
                text = "NOTES",
                color = TascadeTheme.colors.onHighlight,
                style = androidx.compose.ui.text.TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontFamily = BebasNeue,
                    fontSize = 12.sp
                )
            )
        }
    }
}
@Composable
fun ProfileIconFocused(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(80.dp)
            .clip(shape = RectangleShape)
            .aspectRatio(1f)
            .background(TascadeTheme.colors.border)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = (-4).dp, y = (-4).dp)
                .background(TascadeTheme.colors.secondary)
                .border(width = 3.dp, color = TascadeTheme.colors.border),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = TascadeTheme.colors.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "PROFILE",
                    color = TascadeTheme.colors.onPrimary,
                    style = androidx.compose.ui.text.TextStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = BebasNeue
                    )
                )
            }
        }
    }
}

@Composable
fun ProfileIconDefault(modifier: Modifier = Modifier, onProfileClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(80.dp)
            .aspectRatio(1f)
            .background(color = TascadeTheme.colors.highlight)
            .clickable(onClick = { onProfileClick() }),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = TascadeTheme.colors.onHighlight
            )
            Text(
                text = "PROFILE",
                color = TascadeTheme.colors.onHighlight,
                style = androidx.compose.ui.text.TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontFamily = BebasNeue,
                    fontSize = 12.sp
                )
            )
        }
    }
}
