package org.aiwolf.Basket;

import java.util.ArrayList;
import org.aiwolf.client.lib.*;
import org.aiwolf.common.data.*;

import org.aiwolf.client.lib.ComingoutContentBuilder;
import org.aiwolf.client.lib.Content;
import org.aiwolf.client.lib.EstimateContentBuilder;
import org.aiwolf.client.lib.RequestContentBuilder;
import org.aiwolf.client.lib.VoteContentBuilder;
import org.aiwolf.common.data.Agent;
import org.aiwolf.common.data.Role;
import org.aiwolf.common.data.Talk;
import org.aiwolf.common.net.GameInfo;
import org.aiwolf.common.net.GameSetting;



/** 村人役エージェントクラス　＋　五十嵐 doFO 追加 */
public class BasketVillager extends BasketBasePlayer {

	boolean f = true;
	Parameters params;
	boolean update_sh = true;
    boolean doFO = false;
    double ContentRand;

	public void initialize(GameInfo gameInfo, GameSetting gameSetting) {
		super.initialize(gameInfo, gameSetting);
		if (f) {
			params = new Parameters(numAgents);
			sh = new StateHolder(numAgents);
			f = false;
		}
		ArrayList<Integer> fixed = new ArrayList<Integer>();
		fixed.add(meint);
		sh.process(params, gamedata);

		gamedata.clear();
		sh.head = 0;

		sh.game_init(fixed, meint, numAgents, Util.VILLAGER, params);
		update_sh = true;
		before = -1;

			persuasion.mySeer = null;
	}

	protected Agent chooseVote() {
		gamedata.add(new GameData(DataType.VOTESTART, day, meint, meint, false));

		sh.process(params, gamedata);
		// 参照元はnullだけを確認する。自己・死亡者などの補正を追加しない。
		if (persuasion.requestedVoteTarget != null) {
			return persuasion.requestedVoteTarget;
		}

		int c = 0;

		//if(sh.gamestate.cnt_vote(meint) * 2 >= currentGameInfo.getAliveAgentList().size()){
		if (numAgents == 5) {
			c = chooseMostLikelyWerewolf();
		} else {
			c = chooseMostLikelyExecuted(getAliveAgentsCount() * 0.5);
			if (c == -1) {
				c = chooseMostLikelyWerewolf();
			}
		}
		if (!isValidIdx(c)) {
			return null;
		}
		return currentGameInfo.getAgentList().get(c);
	}

	protected String chooseTalk() {
		if (lastTurn == -1 || (lastTalkTurn == lastTurn)) {
			gamedata.add(new GameData(DataType.TURNSTART, day, meint, meint, false));
			lastTurn++;
		}

		sh.process(params, gamedata);
		System.out.println("GAMETURN = " + lastTurn + " " + sh.gamestate.turn);

		lastTalkTurn = lastTurn;

		boolean condition = false;
		if (numAgents == 5) {
			condition = ((day == 1 || day == 2) && sh.gamestate.turn <= 3 && sh.gamestate.turn >= 2);
		} else {
			condition = (day < max_day && sh.gamestate.turn <= 4 && sh.gamestate.turn >= 2);
		}

		// フルオープンの処理　＋　五十嵐　if(!doFO)　追加
		if(!doFO) {
			doFO = true;
			return (new Content(new RequestContentBuilder(Content.ANY, new Content(new ComingoutContentBuilder(Content.ANY,Role.ANY))))).getText();
		}
		
		if (condition) {
			int tu = sh.gamestate.turn - 2;
			for (int j = 0; j < rs; j++) {
				System.out.print(Util.role_int_to_string[j] + " ");
			}
			System.out.println();
			for (int i = 0; i < numAgents; i++) {
				System.out.print("agent" + i + " " + agentkoudou[day][tu][i]);
				for (int j = 0; j < rs; j++) {
					System.out.print(" " + agentScore[day][tu][i][j]);
				}
				System.out.println();
			}
			if (day == 1 && sh.gamestate.turn == 2) {
				pred = 0;
				double mm = 0;
				for (int i = 0; i < numAgents; i++)
					if (i != meint && sh.gamestate.agents[i].Alive) {
						if (mm < agentScore[day][tu][i][Util.WEREWOLF]) {
							mm = agentScore[day][tu][i][Util.WEREWOLF];
							pred = i;
						}
					}
				System.out.println("pred = " + pred);
			}

		}
		updateState(sh);
		if (update_sh) {
			update_sh = false;
			sh.serach(1000);
		}

		double mn = -1;
		int c = 0;

		for (int i = 0; i < numAgents; i++) {
			System.out.print(sh.rp.getProb(i, Util.WEREWOLF) + " ");
		}
		System.out.println();

		if (numAgents == 5) {
			if (day == 1 && sh.gamestate.turn == 1) {
				talkQueue.offer(Content.SKIP);
				return null;
			}
		} else {
			if (day == 1 && sh.gamestate.turn == 1) {
				//return Talk.SKIP;
			}
		}
		if (numAgents == 5) {
			c = chooseMostLikelyWerewolf();
		} else {
			c = chooseMostLikelyExecuted(getAliveAgentsCount() * 0.7);
			if (c == -1) {
				c = chooseMostLikelyWerewolf();
			}
		}
		System.out.println("willvote " + (c + 1) + " " + mn);

		if (sh.gamestate.cnt_vote(meint) * 2 >= currentGameInfo.getAliveAgentList().size()) {
			before = -1;
		}
		if (numAgents == 5) {
			if (sh.gamestate.cnt_vote(c) * 2 < currentGameInfo.getAliveAgentList().size()) {
				before = -1;
			}
		}
		if (before != c) {
			if (!isValidIdx(c)) {return null;}
			voteCandidate = currentGameInfo.getAgentList().get(c);
			// この下の行をコメントアウトするとずっとしゃべり続ける多弁になる
			// before = c;
			 {
					ContentRand = Math.random();
					// 30%
					if(ContentRand <= 0.3) {talkQueue.offer(new Content(new VoteContentBuilder(voteCandidate)));}
					// 40%
					else if( ContentRand > 0.3 && ContentRand <= 0.7){talkQueue.offer(new Content(new EstimateContentBuilder(voteCandidate, Role.WEREWOLF)));}
					// 30% REQUEST ANY (VOTE [agent])
					else {talkQueue.offer(new Content(new RequestContentBuilder(Content.ANY, new Content(new VoteContentBuilder(voteCandidate)))));}
			 }
		}
		return null;
	}

	public String whisper() {
		throw new UnsupportedOperationException();
	}

	public Agent attack() {
		throw new UnsupportedOperationException();
	}

	public Agent divine() {
		throw new UnsupportedOperationException();
	}

	public Agent guard() {
		throw new UnsupportedOperationException();
	}


	public void update(GameInfo gameInfo) {
		currentGameInfo = gameInfo;

		for (int i = 0; i < numAgents; i++)
			agents[i].alive = false;
		for (Agent a : gameInfo.getAliveAgentList()) {
			int id = a.getAgentIdx()-1;
			agents[id].alive = true;
		}
		 /**(夜限定)追放されたエージェントを登録	 */
		addExecutedAgent(currentGameInfo.getLatestExecutedAgent());
		/**GameInfo.TalkListからカミングアウト・占い報告・霊媒報告を抽出	 */
		for (int i = talkListHead; i < currentGameInfo.getTalkList().size(); i++) {
			Talk talk = currentGameInfo.getTalkList().get(i);
			Agent talker = talk.getAgent();
			int da = talk.getDay();
			int tu = talk.getTurn();
			int italker = talker.getAgentIdx()-1;




			Content content = new Content(talk.getText());
			if(da < max_day &&  tu < max_turn)agentkoudou[da][tu][italker] = 0;
			switch (content.getTopic()) {
			case COMINGOUT:

				if(roleint.containsKey(content.getRole()) ){
					agents[italker].COrole = content.getRole();


					gamedata.add(new GameData(DataType.CO, day, italker, roleint.get(content.getRole()), false));
				// System.out.println("CO " + italker + " " +
				// content.getRole().toString());
					if(content.getRole() == Role.VILLAGER){
						if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 1;
					}else if(content.getRole() == Role.SEER){
						seeres.add(talker);
						if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 2;

					}else if(content.getRole() == Role.MEDIUM){
						if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 3;
					}else{
						if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 0;
					}
				}
				break;
			case DIVINED:
				//System.out.println("DIVINED " + italker + " " + content.getTarget().getAgentIdx()-1-1 + " "
				//		+ content.getResult().toString());
				gamedata.add(new GameData(DataType.TALKDIVINED, day, italker, content.getTarget().getAgentIdx()-1,
						content.getResult() == Species.HUMAN));
				divinationList.add(new Judge(day, talker, content.getTarget(), content.getResult()));
				seeres.add(talker);

				if(da < max_day &&  tu < max_turn) {
					if(content.getResult() == Species.HUMAN){
						agentkoudou[da][tu][italker] = 4;
					}else{
						agentkoudou[da][tu][italker] = 5;
					}
				}
				break;
			case IDENTIFIED:
				identList.add(new Judge(day, talker, content.getTarget(), content.getResult()));
				gamedata.add(new GameData(DataType.ID, day, italker, content.getTarget().getAgentIdx()-1,
						content.getResult() == Species.HUMAN));
				if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 6;
				break;
			case VOTE:
				agents[italker].voteFor = content.getTarget().getAgentIdx()-1;
				gamedata.add(new GameData(DataType.WILLVOTE, day, italker, content.getTarget().getAgentIdx()-1, false));
				// System.out.println("vote " + italker + " " +
				// agentToInt.get(content.getTarget()));
				if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 7;

//占い師の日ごとの占い結果と結果人狼であることの情報が必要
				if(seeres.size() == 1) {
				}

				break;
			case ESTIMATE:
				if (content.getRole() == Role.WEREWOLF) {
					gamedata.add(
							new GameData(DataType.WILLVOTE, day, italker, content.getTarget().getAgentIdx()-1, false));
				}
				// System.out.println("vote " + italker + " " +
				// agentToInt.get(content.getTarget()));
				if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 8;
				break;
			 case OPERATOR:
                // 参照元のOPERATOR分岐と同じ条件・順番で処理する。
                persuasion.receiveRequest(talkQueue, content, talker, me, day,
                        currentGameInfo.getTalkList(),
                        agent -> sh.rp.getProb(agent.getAgentIdx() - 1, Util.WEREWOLF));
                break;
            case SKIP:
				if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 9;
			break;
			case OVER:
				if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 10;
			break;
			default:
				if(da < max_day &&  tu < max_turn) agentkoudou[da][tu][italker] = 0;
				break;
			}
			if(da < max_day && tu < max_turn){
				double ssum = 0;
				for(int k=0;k<rs;k++){
					double sum = 0;
					for(int r = 0;r < N_af; r++){
						sum += af[da][tu][italker][r][k];
					}
					agentScore[da][tu][italker][k] = af[da][tu][italker][agentkoudou[da][tu][italker]][k] / sum;
					//agentScore[da][tu][italker][k]*=agentcnt[k];
					ssum += agentScore[da][tu][italker][k];
				}
				for(int k=0;k<rs;k++){
					agentScore[da][tu][italker][k]/=ssum;
				}
			}

		}
		talkListHead = currentGameInfo.getTalkList().size();
	}
}
