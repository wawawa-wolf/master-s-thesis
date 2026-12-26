package org.aiwolf.Basket;

import java.util.ArrayList;
import org.aiwolf.client.lib.*;
import org.aiwolf.common.data.*;

import org.aiwolf.client.lib.ComingoutContentBuilder;
import org.aiwolf.client.lib.Content;
import org.aiwolf.client.lib.DivinedResultContentBuilder;
import org.aiwolf.client.lib.EstimateContentBuilder;
import org.aiwolf.client.lib.RequestContentBuilder;
import org.aiwolf.client.lib.VoteContentBuilder;
import org.aiwolf.common.data.Agent;
import org.aiwolf.common.data.Judge;
import org.aiwolf.common.data.Role;
import org.aiwolf.common.data.Species;
import org.aiwolf.common.data.Talk;
import org.aiwolf.common.net.GameInfo;
import org.aiwolf.common.net.GameSetting;


// 占い師役エージェントクラス  ＋　五十嵐 doFO 追加 */
public class BasketSeer extends BasketBasePlayer {
	// COしたかどうか
	int comingoutDay;
	boolean isCameout;
    boolean doFO = false;

	Judge divination;

	boolean[] divined;
	boolean f = true;
	Parameters params;
	boolean doCO = false;
	boolean houkoku = true;
	boolean pos;
	boolean update_sh = true;
    double ContentRand;

	public void initialize(GameInfo gameInfo, GameSetting gameSetting) {
		super.initialize(gameInfo, gameSetting);
		if (f) {
			params = new Parameters(numAgents);

			sh = new StateHolder(numAgents);

			f = false;
		}
		update_sh = true;
		pos = false;
		doCO = false;
		houkoku = true;

		divined = new boolean[numAgents];
		for (int i = 0; i < numAgents; i++)
			divined[i] = false;
		ArrayList<Integer> fixed = new ArrayList<Integer>();
		fixed.add(meint);
		sh.process(params, gamedata);
		gamedata.clear();
		sh.head = 0;
		sh.game_init(fixed, meint, numAgents, Util.SEER, params);

		before = -1;

	}

	public void dayStart() {
		super.dayStart();
		divination = currentGameInfo.getDivineResult();
		if (divination != null) {
			divined[divination.getTarget().getAgentIdx() - 1] = true;
			houkoku = false;
			gamedata.add(new GameData(DataType.DIVINED,
				day, meint,
				divination.getTarget().getAgentIdx() - 1,
				divination.getResult() == Species.HUMAN));
		}
		sh.process(params, gamedata);
	}
	
	// これはなんだ？
	protected void init() {

	}

	// 投票の時に使うメソッド？
	protected Agent chooseVote() {
		gamedata.add(new GameData(DataType.VOTESTART, day, meint, meint, false));

		sh.process(params, gamedata);

		int c = chooseMostLikelyWerewolf();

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
		lastTalkTurn = lastTurn;

		updateState(sh);

		// フルオープンの処理　＋　五十嵐　if(!doFO)　追加
		if(!doFO) {
			doFO = true;
			
			return (new Content(new RequestContentBuilder(Content.ANY, new Content(new ComingoutContentBuilder(Content.ANY,Role.ANY))))).getText();
		}
		
		if (update_sh) {
			System.out.println("SEARCH");
			update_sh = false;
			sh.serach(1000);
		}

		int c = 0;

		for (int i = 0; i < numAgents; i++) {
			System.out.print(sh.rp.getProb(i, Util.WEREWOLF) + " ");
		}
		System.out.println();
		c = chooseMostLikelyWerewolf();
		if (getAliveAgentsCount() <= 3) {
			if (!pos) {
				pos = true;
				double all = 0;
				double alive = 0;
				for (int i = 0; i < numAgents; i++) {
					all += sh.rp.getProb(i, Util.POSSESSED);
					if (sh.gamestate.agents[i].Alive) {
						alive += sh.rp.getProb(i, Util.POSSESSED);
					}
				}
				if (alive > 0.5 * all) {
					doCO = true;
					houkoku = true;
					talkQueue.offer(new Content(new ComingoutContentBuilder(me, Role.WEREWOLF)));
					return null;
				}
			}
		}

		if (!doCO) {
			doCO = true;
			talkQueue.offer(new Content(new ComingoutContentBuilder(me, Role.SEER)));
			return null;

		}
		voteCandidate = currentGameInfo.getAgentList().get(c);
		before = c;
		if (!houkoku) {
            houkoku = true;
            persuasion.enqueueSeerCampaign(talkQueue, numAgents, day, voteCandidate, divination);
            return null;
        }
		return null;
	}

	public Agent divine() {
		sh.process(params, gamedata);
		sh.update();
		double mn = -1;
		int c = -1;

		for (int i = 0; i < numAgents; i++) {
			if (i != meint) {
				if (sh.gamestate.agents[i].Alive) {
					if (!divined[i]) {
						double score = sh.rp.getProb(i, Util.WEREWOLF);
						if (mn < score) {
							mn = score;
							c = i;
						}
					}
				}
			}
		}

		if (!isValidIdx(c)) {
			return null;
		}

		return currentGameInfo.getAgentList().get(c);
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

			persuasion.observeOwnRequest(talkQueue, talk, me, day);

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
